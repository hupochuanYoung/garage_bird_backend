package com.tothemoon.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.dashboard.DashboardDTO;
import com.tothemoon.dto.job.CreateJobDTO;
import com.tothemoon.dto.job.JobDTO;
import com.tothemoon.dto.job.JobScheduleDTO;
import com.tothemoon.dto.job.JobStageDTO;
import com.tothemoon.entity.*;
import com.tothemoon.enums.*;
import com.tothemoon.mapper.CustomerMapper;
import com.tothemoon.mapper.JobMapper;
import com.tothemoon.mapper.VehicleMapper;
import com.tothemoon.repository.*;
import com.tothemoon.util.TextUtils;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

import static com.tothemoon.util.Preconditions.*;

@Service
@Transactional
public class JobService {
  private final GarageRepository garages;
  private final JobRepository jobs;
  private final JobItemRepository jobItems;
  private final JobStatusChangeRepository changes;
  private final CustomerRepository customers;
  private final VehicleRepository vehicles;
  private final GarageServiceRepository catalog;
  private final RequestRepository requests;
  private final RequestItemRepository requestItems;
  private final QuoteRepository quotes;
  private final QuoteItemRepository quoteItems;
  private final GarageService gs;
  private final ProfileService profiles;
  private final JobMapper jm;
  private final CustomerMapper cm;
  private final VehicleMapper vm;
  private final ObjectMapper om;

  public JobService(GarageRepository garages, JobRepository jobs, JobItemRepository jobItems, JobStatusChangeRepository changes, CustomerRepository customers, VehicleRepository vehicles, GarageServiceRepository catalog, RequestRepository requests, RequestItemRepository requestItems, QuoteRepository quotes, QuoteItemRepository quoteItems, GarageService gs, ProfileService profiles, JobMapper jm, CustomerMapper cm, VehicleMapper vm, ObjectMapper om) {
    this.garages = garages;
    this.jobs = jobs;
    this.jobItems = jobItems;
    this.changes = changes;
    this.customers = customers;
    this.vehicles = vehicles;
    this.catalog = catalog;
    this.requests = requests;
    this.requestItems = requestItems;
    this.quotes = quotes;
    this.quoteItems = quoteItems;
    this.gs = gs;
    this.profiles = profiles;
    this.jm = jm;
    this.cm = cm;
    this.vm = vm;
    this.om = om;
  }

  private static boolean yes(Boolean b) {
    return Boolean.TRUE.equals(b);
  }

  /**
   * Board-style workflow: a job can move from any stage to any other stage, forwards, backwards or jumping.
   * The per-target requirements (reason, priced items, capacity) are checked in {@link #stage}.
   */
  public static boolean permitted(JobStage from, JobStage to) {
    return from != to;
  }

  private List<JobItemEntity> items(long g, long id) {
    return jobItems.findByGarageIdAndJobIdOrderBySortOrderAscIdAsc(g, id);
  }

  private JobDTO map(JobEntity j, boolean detail) {
    long g = j.getGarageId();
    return jm.toDto(j, items(g, j.getId()), detail ? changes.findByGarageIdAndJobIdOrderByChangedAtAscIdAsc(g, j.getId()) : List.of(), detail);
  }

  public JobDTO get(long g, long id) {
    return map(jobs.getOrThrow(g, id), true);
  }

  public PageDTO<JobDTO> jobs(long g, LocalDate date, LocalDate from, LocalDate to, List<JobStage> stage, Long customer, Long vehicle, String search, int p, int size) {
    require(date == null || from == null && to == null, "date and range are exclusive");
    require(from == null || to == null || !from.isAfter(to), "Invalid dates");
    // Batch items for the page instead of fetching them individually.
    Collection<JobStage> stages = stage == null || stage.isEmpty() ? EnumSet.allOf(JobStage.class) : stage;
    Page<JobEntity> rows = jobs.filter(g, date, from, to, stages, customer, vehicle, TextUtils.likePattern(search), pageable(p, size));
    PageDTO<JobEntity> base = toPage(rows, java.util.function.Function.identity());
    if (base.items().isEmpty()) return new PageDTO<>(List.of(), p, size, base.totalElements(), base.totalPages());
    Map<Long, List<JobItemEntity>> grouped = jobItems.findByGarageIdAndJobIdInOrderBySortOrderAscIdAsc(g, base.items().stream().map(JobEntity::getId).toList()).stream().collect(java.util.stream.Collectors.groupingBy(JobItemEntity::getJobId));
    return new PageDTO<>(base.items().stream().map(j -> jm.toDto(j, grouped.getOrDefault(j.getId(), List.of()), List.of(), false)).toList(), p, size, base.totalElements(), base.totalPages());
  }

  private void log(JobEntity j, JobStage from, JobStage to, String actor, String note) {
    JobStatusChangeEntity e = new JobStatusChangeEntity();
    e.setGarageId(j.getGarageId());
    e.setJobId(j.getId());
    e.setFromStage(from);
    e.setToStage(to);
    e.setChangedBy(actor);
    e.setNote(note);
    e.setChangedAt(Instant.now());
    changes.saveAndFlush(e);
  }

  private void overNote(JobEntity j, boolean over, String reason) {
    if (over && reason != null)
      j.setInternalNote(Objects.toString(j.getInternalNote(), "") + "\nOver capacity: " + reason);
  }

  private void itemCheck(long g, JobItemEntity x) {
    if (x.getServiceId() != null) catalog.getOrThrow(g, x.getServiceId());
    require(x.getDescription() != null && !x.getDescription().isBlank() && x.getQuantityHundredths() > 0, "Invalid item");
    require(x.getUnitPriceCents() == null || x.getUnitPriceCents() >= 0, "Price must be nonnegative");
    require(x.getVatRateBp() == null || x.getVatRateBp() >= 0, "Invalid VAT");
  }

  private void mileage(JobEntity j, Integer value, OdometerUnit unit) {
    require((value == null) == (unit == null), "Mileage and unit must be paired");
    if (value == null) return;
    require(value >= 0, "Invalid mileage");
    VehicleEntity v = vehicles.getOrThrow(j.getGarageId(), j.getVehicleId());
    conflict(v.getLastOdometerValue() == null || v.getLastOdometerUnit() == unit && value >= v.getLastOdometerValue(), "Mileage correction requires manual review");
    j.setOdometerValue(value);
    j.setOdometerUnit(unit);
    v.setLastOdometerValue(value);
    v.setLastOdometerUnit(unit);
  }

  public Creation create(long g, CreateJobDTO in, String key, String actor, boolean overPermission) {
    GarageEntity garage = garages.lockOrThrow(g);
    String fingerprint;
    try {
      fingerprint = RequestQuoteService.hash(om.writeValueAsString(in));
    } catch (Exception e) {
      throw new IllegalArgumentException("Invalid job input");
    }
    if (in.requestId() != null) {
      var existing = jobs.findByGarageIdAndRequestId(g, in.requestId());
      if (existing.isPresent()) {
        conflict(Objects.equals(existing.get().getCreationFingerprint(), fingerprint), "Request already converted");
        return new Creation(map(existing.get(), true), false);
      }
    } else require(key != null && !key.isBlank() && key.length() <= 128, "Idempotency-Key required");
    if (key != null) {
      require(!key.isBlank() && key.length() <= 128, "Invalid Idempotency-Key");
      var existing = jobs.findByGarageIdAndIdempotencyKey(g, key);
      if (existing.isPresent()) {
        conflict(fingerprint.equals(existing.get().getCreationFingerprint()), "Idempotency-Key reused with different input");
        return new Creation(map(existing.get(), true), false);
      }
    }
    boolean booking = in.mode() == JobCreateMode.BOOKING;
    require(booking || in.mode() == JobCreateMode.WALK_IN, "Invalid job mode");
    require(booking || in.requestId() == null && in.acceptedQuoteId() == null && in.scheduledDate() == null && in.scheduledBucket() == null, "Walk-in cannot carry booking fields");
    boolean over = yes(in.allowOverCapacity());
    require(!over || overPermission, "Over-capacity requires administrator");
    if (booking) gs.checkBooking(garage, in.scheduledDate(), in.scheduledBucket(), null, over, in.overCapacityReason());
    require((in.customerId() == null) == (in.newCustomer() != null) && (in.vehicleId() == null) == (in.newVehicle() != null), "Select or create a customer and vehicle");
    RequestEntity r = in.requestId() == null ? null : requests.getOrThrow(g, in.requestId());
    QuoteEntity q = in.acceptedQuoteId() == null ? null : quotes.getOrThrow(g, in.acceptedQuoteId());
    if (r != null) {
      conflict(r.isOpen(), "Request not open");
      if (q == null)
        conflict(!quotes.existsByGarageIdAndRequestIdAndStatus(g, r.getId(), QuoteStatus.ACCEPTED), "Use accepted quote");
      require(in.items() == null || in.items().isEmpty(), "Converted request items are copied");
    }
    if (q != null)
      conflict(r != null && Objects.equals(r.getId(), q.getRequestId()) && q.getStatus() == QuoteStatus.ACCEPTED, "Accepted quote mismatch");
    CustomerEntity c = in.customerId() != null ? customers.getOrThrow(g, in.customerId()) : profiles.createCustomer(g, in.newCustomer());
    conflict(c.getArchivedAt() == null, "Customer is archived");
    VehicleEntity v = in.vehicleId() != null ? vehicles.getOrThrow(g, in.vehicleId()) : profiles.createVehicle(g, in.newVehicle());
    JobEntity j = new JobEntity();
    j.setGarageId(g);
    j.setCustomerId(c.getId());
    j.setVehicleId(v.getId());
    j.setRequestId(r == null ? null : r.getId());
    j.setQuoteId(q == null ? null : q.getId());
    j.setCustomerSnapshotJson(cm.toSnapshotJson(c, Instant.now()));
    j.setVehicleSnapshotJson(vm.toSnapshotJson(v, Instant.now()));
    j.setJobNumber("J-" + UUID.randomUUID());
    j.setSource(r != null ? r.getSource() : booking ? RequestSource.PHONE : RequestSource.WALK_IN);
    j.setStage(booking ? JobStage.BOOKED : JobStage.CHECKED_IN);
    j.setScheduledDate(in.scheduledDate());
    j.setScheduledBucket(in.scheduledBucket());
    j.setEstimatedMinutes(in.estimatedMinutes());
    j.setCurrency(garage.getCurrency());
    j.setCustomerNote(in.customerNote());
    j.setInternalNote(in.internalNote());
    j.setIdempotencyKey(key == null ? "request:" + in.requestId() : key);
    j.setCreationFingerprint(fingerprint);
    overNote(j, over, in.overCapacityReason());
    jobs.saveAndFlush(j);
    int order = 0;
    if (q != null) {
      for (var x : quoteItems.findByGarageIdAndQuoteIdOrderBySortOrderAscIdAsc(g, q.getId())) {
        var i = new JobItemEntity();
        i.setGarageId(g);
        i.setJobId(j.getId());
        i.setQuoteItemId(x.getId());
        i.setServiceId(x.getServiceId());
        i.setDescription(x.getDescription());
        i.setQuantityHundredths(x.getQuantityHundredths());
        i.setUnit(x.getUnit());
        i.setUnitPriceCents(x.getUnitPriceCents());
        i.setVatRateBp(x.getVatRateBp());
        i.setSortOrder(order++);
        jobItems.saveAndFlush(i);
      }
    } else if (r != null) {
      for (var x : requestItems.findByGarageIdAndRequestIdOrderBySortOrderAscIdAsc(g, r.getId())) {
        var i = new JobItemEntity();
        i.setGarageId(g);
        i.setJobId(j.getId());
        i.setServiceId(x.getServiceId());
        i.setDescription(x.getDescription());
        i.setQuantityHundredths(x.getQuantityHundredths());
        i.setSortOrder(order++);
        jobItems.saveAndFlush(i);
      }
      if (order == 0 && r.getCustomerNote() != null) {
        var i = new JobItemEntity();
        i.setGarageId(g);
        i.setJobId(j.getId());
        i.setDescription(r.getCustomerNote());
        i.setSortOrder(order++);
        jobItems.saveAndFlush(i);
      }
    } else {
      require(in.items() != null && !in.items().isEmpty(), "Job items required");
      for (var x : in.items()) {
        require(x.id() == null && (x.operation() == null || x.operation() == JobItemOperation.ADD), "Only ADD on creation");
        var i = jm.fromItemInput(g, j.getId(), x, order++);
        itemCheck(g, i);
        jobItems.saveAndFlush(i);
      }
    }
    if (!booking) mileage(j, in.odometerValue(), in.odometerUnit());
    if (r != null) {
      r.setCustomerId(c.getId());
      r.setVehicleId(v.getId());
      quotes.findByGarageIdAndRequestId(g, r.getId())
        .filter(quote -> quote.getStatus() == QuoteStatus.DRAFT || quote.getStatus() == QuoteStatus.PUBLISHED)
        .ifPresent(quote -> quote.cancel("CONVERTED"));
      r.setStatus(RequestStatus.CONVERTED);
    }
    log(j, null, j.getStage(), actor, over ? in.overCapacityReason() : null);
    return new Creation(map(j, true), true);
  }

  public JobDTO update(long g, long id, JobDTO jobDTO) {
    garages.lockOrThrow(g);
    var j = jobs.getOrThrow(g, id);
    conflict(j.getStage() != JobStage.COLLECTED, "Collected job is read-only");
    if (jobDTO.estimatedMinutes() != null) j.setEstimatedMinutes(jobDTO.estimatedMinutes());
    if (jobDTO.customerNote() != null) j.setCustomerNote(com.tothemoon.util.TextUtils.trimToNull(jobDTO.customerNote()));
    if (jobDTO.internalNote() != null) j.setInternalNote(com.tothemoon.util.TextUtils.trimToNull(jobDTO.internalNote()));
    return map(j, true);
  }

  public JobDTO reschedule(long g, long id, JobScheduleDTO in, boolean overPermission) {
    var garage = garages.lockOrThrow(g);
    var j = jobs.getOrThrow(g, id);
    conflict(j.getStage() == JobStage.BOOKED, "Only booked jobs can be rescheduled");
    boolean over = yes(in.allowOverCapacity());
    require(!over || overPermission, "Over-capacity requires administrator");
    gs.checkBooking(garage, in.scheduledDate(), in.scheduledBucket(), id, over, in.overCapacityReason());
    j.setScheduledDate(in.scheduledDate());
    j.setScheduledBucket(in.scheduledBucket());
    overNote(j, over, in.overCapacityReason());
    return map(j, true);
  }

  public JobDTO stage(long g, long id, JobStageDTO in, String actor, boolean overPermission) {
    var garage = garages.lockOrThrow(g);
    var j = jobs.getOrThrow(g, id);
    var from = j.getStage();
    var to = in.targetStage();
    if (from == to) return map(j, true);
    conflict(permitted(from, to), "Illegal stage transition");
    if (to == JobStage.BOOKED) {
      boolean over = yes(in.allowOverCapacity());
      require(!over || overPermission, "Over-capacity requires administrator");
      gs.checkBooking(garage, j.getScheduledDate(), j.getScheduledBucket(), id, over, in.overCapacityReason());
      overNote(j, over, in.overCapacityReason());
    }
    if (to == JobStage.ON_HOLD) {
      require(in.holdReason() != null && in.reason() != null && !in.reason().isBlank(), "Hold reason required");
      j.setHoldReason(in.holdReason());
    } else j.setHoldReason(null);
    if (to == JobStage.CANCELLED || to == JobStage.NO_SHOW) {
      require(in.reason() != null && !in.reason().isBlank(), "Reason required");
      j.setCancellationReason(in.reason());
    } else j.setCancellationReason(null);
    if (to == JobStage.CHECKED_IN) mileage(j, in.odometerValue(), in.odometerUnit());
    if (to == JobStage.READY) {
      var live = items(g, id).stream().filter(x -> x.getStatus() != JobItemStatus.CANCELLED).toList();
      conflict(!live.isEmpty() && live.stream().allMatch(x -> x.getStatus() == JobItemStatus.COMPLETED && x.getUnitPriceCents() != null && x.getVatRateBp() != null), "Complete and price all active items");
      j.setFinalPriceCents(jm.pricedTotal(live));
      if (live.stream().anyMatch(x -> x.getServiceId() != null && catalog.getOrThrow(g, x.getServiceId()).getCategory() == ServiceCategory.SERVICING)) {
        var v = vehicles.getOrThrow(g, j.getVehicleId());
        LocalDate now = LocalDate.now(ZoneId.of(garage.getTimezone()));
        if (v.getLastServiceDate() == null || v.getLastServiceDate().isBefore(now)) v.setLastServiceDate(now);
      }
    }
    j.setStage(to);
    log(j, from, to, actor, in.reason());
    return map(j, true);
  }

  public JobDTO updateItems(long g, long id, List<JobDTO.JobItemDTO> in) {
    garages.lockOrThrow(g);
    var j = jobs.getOrThrow(g, id);
    conflict(!List.of(JobStage.READY, JobStage.COLLECTED, JobStage.CANCELLED, JobStage.NO_SHOW).contains(j.getStage()), "Job items are read-only");
    int order = items(g, id).stream().mapToInt(JobItemEntity::getSortOrder).max().orElse(0) + 1;
    for (var x : in) {
      require(x != null && x.operation() != null, "Explicit item operation required");
      switch (x.operation()) {
        case ADD -> {
          require(x.id() == null, "ADD cannot include id");
          var i = jm.fromItemInput(g, id, x, order++);
          itemCheck(g, i);
          jobItems.saveAndFlush(i);
        }
        case UPDATE, CANCEL -> {
          require(x.id() != null, "Item id required");
          var i = jobItems.getOrThrow(g, x.id());
          if (!Objects.equals(i.getJobId(), id)) throw missing();
          conflict(i.getStatus() != JobItemStatus.CANCELLED, "Cancelled item cannot be modified");
          if (x.operation() == JobItemOperation.CANCEL) {
            require(x.note() != null && !x.note().isBlank(), "Cancellation note required");
            i.setStatus(JobItemStatus.CANCELLED);
            i.setNote(x.note());
          } else {
            require(x.status() != JobItemStatus.CANCELLED, "Use CANCEL operation");
            if (!Objects.equals(i.getUnitPriceCents(), x.unitPriceCents()))
              require(x.note() != null && !x.note().isBlank(), "Price adjustment requires evidence");
            jm.applyItemInput(i, x);
            if (x.status() != null) i.setStatus(x.status());
            itemCheck(g, i);
          }
        }
      }
    }
    return map(j, true);
  }

  public DashboardDTO dashboard(long g) {
    var garage = garages.getOrThrow(g);
    var today = LocalDate.now(ZoneId.of(garage.getTimezone()));
    var rs = requests.findAllByGarageIdOrderByIdAsc(g);
    var qs = quotes.findAllByGarageIdOrderByIdAsc(g);
    var js = jobs.findAllByGarageIdOrderByIdAsc(g);
    var appointments = js.stream().filter(j -> j.getScheduledDate() != null
      && !List.of(JobStage.CANCELLED, JobStage.NO_SHOW).contains(j.getStage())).toList();
    var booked = js.stream().filter(j -> j.getStage() == JobStage.BOOKED && j.getScheduledDate() != null).toList();
    var converted = new HashSet<Long>();
    for (var job : js) if (job.getRequestId() != null) converted.add(job.getRequestId());
    var accepted = new HashSet<Long>();
    var published = new HashSet<Long>();
    for (var quote : qs) {
      if (quote.getStatus() == QuoteStatus.ACCEPTED) accepted.add(quote.getRequestId());
      if (quote.effectiveStatus() == QuoteStatus.PUBLISHED) published.add(quote.getRequestId());
    }
    var waiting = rs.stream().filter(r -> r.getStatus() == RequestStatus.AWAITING_CUSTOMER
      && !converted.contains(r.getId())).toList();
    return new DashboardDTO(
      (int) rs.stream().filter(r -> r.getType() == RequestType.BOOKING && r.getStatus() == RequestStatus.PENDING).count(),
      (int) rs.stream().filter(r -> r.getType() == RequestType.QUOTE && r.getStatus() == RequestStatus.PENDING).count(),
      (int) waiting.stream().filter(r -> published.contains(r.getId())).count(),
      (int) waiting.stream().filter(r -> accepted.contains(r.getId())).count(),
      (int) appointments.stream().filter(j -> today.equals(j.getScheduledDate())).count(),
      (int) appointments.stream().filter(j -> today.plusDays(1).equals(j.getScheduledDate())).count(),
      (int) booked.stream().filter(j -> !j.getScheduledDate().isAfter(today)).count(),
      (int) booked.stream().filter(j -> today.equals(j.getScheduledDate())).count(),
      (int) booked.stream().filter(j -> j.getScheduledDate().isBefore(today)).count(),
      count(js, JobStage.CHECKED_IN), count(js, JobStage.IN_PROGRESS), count(js, JobStage.ON_HOLD), count(js, JobStage.READY));
  }

  private int count(List<JobEntity> jobs, JobStage s) {
    return (int) jobs.stream().filter(j -> j.getStage() == s).count();
  }

  public record Creation(JobDTO job, boolean created) {
  }
}
