package com.tothemoon.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.dashboard.DashboardDTO;
import com.tothemoon.dto.job.*;
import com.tothemoon.entity.*;
import com.tothemoon.enums.*;
import com.tothemoon.mapper.CustomerMapper;
import com.tothemoon.mapper.JobMapper;
import com.tothemoon.mapper.VehicleMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

import static com.tothemoon.service.TenantData.*;

@Service
@Transactional
public class JobService {
  private final TenantData d;
  private final GarageService gs;
  private final ProfileService profiles;
  private final JobMapper jm;
  private final CustomerMapper cm;
  private final VehicleMapper vm;
  private final ObjectMapper om;

  public JobService(TenantData d, GarageService gs, ProfileService profiles, JobMapper jm, CustomerMapper cm, VehicleMapper vm, ObjectMapper om) {
    this.d = d;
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

  public static boolean permitted(JobStage from, JobStage to) {
    return switch (from) {
      case BOOKED -> List.of(JobStage.CHECKED_IN, JobStage.CANCELLED, JobStage.NO_SHOW).contains(to);
      case CHECKED_IN -> List.of(JobStage.IN_PROGRESS, JobStage.CANCELLED).contains(to);
      case IN_PROGRESS -> List.of(JobStage.ON_HOLD, JobStage.READY, JobStage.CANCELLED).contains(to);
      case ON_HOLD -> List.of(JobStage.IN_PROGRESS, JobStage.CANCELLED).contains(to);
      case READY -> to == JobStage.COLLECTED;
      case CANCELLED, NO_SHOW -> to == JobStage.BOOKED;
      case COLLECTED -> false;
    };
  }

  private List<JobItemEntity> items(long g, long id) {
    return d.list(JobItemEntity.class, g, " and e.jobId=:id", Map.of("id", id), " order by e.sortOrder,e.id");
  }

  private JobDTO map(JobEntity j, boolean detail) {
    long g = j.getGarageId();
    return jm.toDto(j, items(g, j.getId()), detail ? d.list(JobStatusChangeEntity.class, g, " and e.jobId=:id", Map.of("id", j.getId()), " order by e.changedAt,e.id") : List.of(), detail);
  }

  public JobDTO get(long g, long id) {
    return map(d.find(JobEntity.class, g, id), true);
  }

  public PageDTO<JobDTO> jobs(long g, LocalDate date, LocalDate from, LocalDate to, List<JobStage> stage, Long customer, Long vehicle, String search, int p, int size) {
    require(date == null || from == null && to == null, "date and range are exclusive");
    require(from == null || to == null || !from.isAfter(to), "Invalid dates");
    String w = "";
    Map<String, Object> a = new HashMap<>();
    if (date != null) {
      w += " and e.scheduledDate=:date";
      a.put("date", date);
    }
    if (from != null) {
      w += " and e.scheduledDate>=:from";
      a.put("from", from);
    }
    if (to != null) {
      w += " and e.scheduledDate<=:to";
      a.put("to", to);
    }
    if (stage != null && !stage.isEmpty()) {
      w += " and e.stage in :stage";
      a.put("stage", stage);
    }
    if (customer != null) {
      w += " and e.customerId=:customer";
      a.put("customer", customer);
    }
    if (vehicle != null) {
      w += " and e.vehicleId=:vehicle";
      a.put("vehicle", vehicle);
    }
    if (search != null && !search.isBlank()) {
      w += " and (lower(e.jobNumber) like :q or lower(cast(e.customerSnapshotJson as String)) like :q or lower(cast(e.vehicleSnapshotJson as String)) like :q or exists (select c.id from CustomerEntity c where c.garageId=e.garageId and c.id=e.customerId and (lower(c.name) like :q or c.phone like :q)) or exists (select v.id from VehicleEntity v where v.garageId=e.garageId and v.id=e.vehicleId and (lower(v.regNumber) like :q or lower(v.make) like :q or lower(v.model) like :q)))";
      a.put("q", "%" + search.toLowerCase(Locale.ROOT) + "%");
    }
    // Batch items for the page instead of fetching them individually.
    PageDTO<JobEntity> rows = d.page(JobEntity.class, g, w, a, " order by e.scheduledDate desc nulls last,e.id desc", p, size, java.util.function.Function.identity());
    if (rows.items().isEmpty()) return new PageDTO<>(List.of(), p, size, rows.totalElements(), rows.totalPages());
    Map<Long, List<JobItemEntity>> grouped = d.list(JobItemEntity.class, g, " and e.jobId in :ids", Map.of("ids", rows.items().stream().map(JobEntity::getId).toList()), " order by e.sortOrder,e.id").stream().collect(java.util.stream.Collectors.groupingBy(JobItemEntity::getJobId));
    return new PageDTO<>(rows.items().stream().map(j -> jm.toDto(j, grouped.getOrDefault(j.getId(), List.of()), List.of(), false)).toList(), p, size, rows.totalElements(), rows.totalPages());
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
    d.insert(e);
  }

  private void overNote(JobEntity j, boolean over, String reason) {
    if (over && reason != null)
      j.setInternalNote(Objects.toString(j.getInternalNote(), "") + "\nOver capacity: " + reason);
  }

  private void itemCheck(long g, JobItemEntity x) {
    if (x.getServiceId() != null) d.find(GarageServiceEntity.class, g, x.getServiceId());
    require(x.getDescription() != null && !x.getDescription().isBlank() && x.getQuantityHundredths() > 0, "Invalid item");
    require(x.getUnitPriceCents() == null || x.getUnitPriceCents() >= 0, "Price must be nonnegative");
    require(x.getVatRateBp() == null || x.getVatRateBp() >= 0, "Invalid VAT");
  }

  private void mileage(JobEntity j, Integer value, OdometerUnit unit) {
    require((value == null) == (unit == null), "Mileage and unit must be paired");
    if (value == null) return;
    require(value >= 0, "Invalid mileage");
    VehicleEntity v = d.find(VehicleEntity.class, j.getGarageId(), j.getVehicleId());
    conflict(v.getLastOdometerValue() == null || v.getLastOdometerUnit() == unit && value >= v.getLastOdometerValue(), "Mileage correction requires manual review");
    j.setOdometerValue(value);
    j.setOdometerUnit(unit);
    v.setLastOdometerValue(value);
    v.setLastOdometerUnit(unit);
  }

  public Creation create(long g, CreateJobDTO in, String key, String actor, boolean overPermission) {
    GarageEntity garage = d.garage(g, true);
    String fingerprint;
    try {
      fingerprint = RequestQuoteService.hash(om.writeValueAsString(in));
    } catch (Exception e) {
      throw new IllegalArgumentException("Invalid job input");
    }
    if (in.requestId() != null) {
      var existing = d.list(JobEntity.class, g, " and e.requestId=:id", Map.of("id", in.requestId()), "").stream().findFirst();
      if (existing.isPresent()) {
        conflict(Objects.equals(existing.get().getCreationFingerprint(), fingerprint), "Request already converted");
        return new Creation(map(existing.get(), true), false);
      }
    } else require(key != null && !key.isBlank() && key.length() <= 128, "Idempotency-Key required");
    if (key != null) {
      require(!key.isBlank() && key.length() <= 128, "Invalid Idempotency-Key");
      var existing = d.list(JobEntity.class, g, " and e.idempotencyKey=:key", Map.of("key", key), "").stream().findFirst();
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
    RequestEntity r = in.requestId() == null ? null : d.find(RequestEntity.class, g, in.requestId());
    QuoteEntity q = in.acceptedQuoteId() == null ? null : d.find(QuoteEntity.class, g, in.acceptedQuoteId());
    if (r != null) {
      conflict(!List.of(RequestStatus.CLOSED, RequestStatus.SPAM, RequestStatus.CONVERTED).contains(r.getStatus()), "Request not open");
      if (q == null)
        conflict(d.list(QuoteEntity.class, g, " and e.requestId=:id and e.status=:s", Map.of("id", r.getId(), "s", QuoteStatus.ACCEPTED), "").isEmpty(), "Use accepted quote");
      require(in.items() == null || in.items().isEmpty(), "Converted request items are copied");
    }
    if (q != null)
      conflict(r != null && Objects.equals(r.getId(), q.getRequestId()) && q.getStatus() == QuoteStatus.ACCEPTED, "Accepted quote mismatch");
    CustomerEntity c = in.customerId() != null ? d.find(CustomerEntity.class, g, in.customerId()) : profiles.createCustomer(g, in.newCustomer());
    conflict(c.getArchivedAt() == null, "Customer is archived");
    VehicleEntity v = in.vehicleId() != null ? d.find(VehicleEntity.class, g, in.vehicleId()) : profiles.createVehicle(g, in.newVehicle());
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
    d.insert(j);
    int order = 0;
    if (q != null) {
      for (var x : d.list(QuoteItemEntity.class, g, " and e.quoteId=:id", Map.of("id", q.getId()), " order by e.sortOrder,e.id")) {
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
        d.insert(i);
      }
    } else if (r != null) {
      for (var x : d.list(RequestItemEntity.class, g, " and e.requestId=:id", Map.of("id", r.getId()), " order by e.sortOrder,e.id")) {
        var i = new JobItemEntity();
        i.setGarageId(g);
        i.setJobId(j.getId());
        i.setServiceId(x.getServiceId());
        i.setDescription(x.getDescription());
        i.setQuantityHundredths(x.getQuantityHundredths());
        i.setSortOrder(order++);
        d.insert(i);
      }
      if (order == 0 && r.getCustomerNote() != null) {
        var i = new JobItemEntity();
        i.setGarageId(g);
        i.setJobId(j.getId());
        i.setDescription(r.getCustomerNote());
        i.setSortOrder(order++);
        d.insert(i);
      }
    } else {
      require(in.items() != null && !in.items().isEmpty(), "Job items required");
      for (var x : in.items()) {
        require(x.itemId() == null && (x.operation() == null || x.operation() == JobItemOperation.ADD), "Only ADD on creation");
        var i = jm.fromItemInput(g, j.getId(), x, order++);
        itemCheck(g, i);
        d.insert(i);
      }
    }
    if (!booking) mileage(j, in.odometerValue(), in.odometerUnit());
    if (r != null) {
      r.setCustomerId(c.getId());
      r.setVehicleId(v.getId());
      r.setStatus(RequestStatus.CONVERTED);
    }
    log(j, null, j.getStage(), actor, over ? in.overCapacityReason() : null);
    return new Creation(map(j, true), true);
  }

  public JobDTO update(long g, long id, UpdateJobDTO in, Set<String> fields) {
    d.garage(g, true);
    var j = d.find(JobEntity.class, g, id);
    conflict(j.getStage() != JobStage.COLLECTED, "Collected job is read-only");
    if (fields.contains("estimatedMinutes")) j.setEstimatedMinutes(in.estimatedMinutes());
    if (fields.contains("customerNote")) j.setCustomerNote(in.customerNote());
    if (fields.contains("internalNote")) j.setInternalNote(in.internalNote());
    return map(j, true);
  }

  public JobDTO reschedule(long g, long id, JobScheduleDTO in, boolean overPermission) {
    var garage = d.garage(g, true);
    var j = d.find(JobEntity.class, g, id);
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
    var garage = d.garage(g, true);
    var j = d.find(JobEntity.class, g, id);
    var from = j.getStage();
    var to = in.targetStage();
    if (from == to) return map(j, true);
    conflict(permitted(from, to), "Illegal stage transition");
    if (to == JobStage.BOOKED) {
      conflict(j.getOdometerValue() == null, "Cannot restore checked-in job");
      boolean over = yes(in.allowOverCapacity());
      require(!over || overPermission, "Over-capacity requires administrator");
      gs.checkBooking(garage, j.getScheduledDate(), j.getScheduledBucket(), id, over, in.overCapacityReason());
      j.setCancellationReason(null);
      overNote(j, over, in.overCapacityReason());
    }
    if (to == JobStage.ON_HOLD) {
      require(in.holdReason() != null && in.reason() != null && !in.reason().isBlank(), "Hold reason required");
      j.setHoldReason(in.holdReason());
    } else j.setHoldReason(null);
    if (to == JobStage.CANCELLED || to == JobStage.NO_SHOW) {
      require(in.reason() != null && !in.reason().isBlank(), "Reason required");
      j.setCancellationReason(in.reason());
    }
    if (to == JobStage.CHECKED_IN) mileage(j, in.odometerValue(), in.odometerUnit());
    if (to == JobStage.READY) {
      var live = items(g, id).stream().filter(x -> x.getStatus() != JobItemStatus.CANCELLED).toList();
      conflict(!live.isEmpty() && live.stream().allMatch(x -> x.getStatus() == JobItemStatus.COMPLETED && x.getUnitPriceCents() != null && x.getVatRateBp() != null), "Complete and price all active items");
      j.setFinalPriceCents(jm.pricedTotal(live));
      if (live.stream().anyMatch(x -> x.getServiceId() != null && d.find(GarageServiceEntity.class, g, x.getServiceId()).getCategory() == ServiceCategory.SERVICING)) {
        var v = d.find(VehicleEntity.class, g, j.getVehicleId());
        LocalDate now = LocalDate.now(ZoneId.of(garage.getTimezone()));
        if (v.getLastServiceDate() == null || v.getLastServiceDate().isBefore(now)) v.setLastServiceDate(now);
      }
    }
    j.setStage(to);
    log(j, from, to, actor, in.reason());
    return map(j, true);
  }

  public JobDTO updateItems(long g, long id, List<JobItemInputDTO> in) {
    d.garage(g, true);
    var j = d.find(JobEntity.class, g, id);
    conflict(!List.of(JobStage.READY, JobStage.COLLECTED, JobStage.CANCELLED, JobStage.NO_SHOW).contains(j.getStage()), "Job items are read-only");
    int order = items(g, id).stream().mapToInt(JobItemEntity::getSortOrder).max().orElse(0) + 1;
    for (var x : in) {
      require(x.operation() != null, "Explicit item operation required");
      switch (x.operation()) {
        case ADD -> {
          require(x.itemId() == null, "ADD cannot include itemId");
          var i = jm.fromItemInput(g, id, x, order++);
          itemCheck(g, i);
          d.insert(i);
        }
        case UPDATE, CANCEL -> {
          require(x.itemId() != null, "itemId required");
          var i = d.find(JobItemEntity.class, g, x.itemId());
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
    var garage = d.garage(g, false);
    var today = LocalDate.now(ZoneId.of(garage.getTimezone()));
    var rs = d.list(RequestEntity.class, g);
    var qs = d.list(QuoteEntity.class, g);
    var js = d.list(JobEntity.class, g);
    var pending = Set.of(RequestStatus.PENDING, RequestStatus.IN_REVIEW);
    var booked = js.stream().filter(j -> j.getScheduledDate() != null && !List.of(JobStage.CANCELLED, JobStage.NO_SHOW).contains(j.getStage())).toList();
    return new DashboardDTO((int) rs.stream().filter(r -> r.getType() == RequestType.BOOKING && pending.contains(r.getStatus())).count(), (int) rs.stream().filter(r -> r.getType() == RequestType.QUOTE && pending.contains(r.getStatus())).count(), (int) qs.stream().filter(q -> q.getStatus() == QuoteStatus.PUBLISHED && q.getValidUntil() != null && q.getValidUntil().isAfter(Instant.now())).count(), (int) qs.stream().filter(q -> q.getStatus() == QuoteStatus.ACCEPTED && js.stream().noneMatch(j -> Objects.equals(j.getQuoteId(), q.getId())) && rs.stream().anyMatch(r -> Objects.equals(r.getId(), q.getRequestId()) && r.getStatus() == RequestStatus.AWAITING_CUSTOMER)).count(), (int) booked.stream().filter(j -> today.equals(j.getScheduledDate())).count(), (int) booked.stream().filter(j -> today.plusDays(1).equals(j.getScheduledDate())).count(), (int) booked.stream().filter(j -> j.getStage() == JobStage.BOOKED && !j.getScheduledDate().isAfter(today)).count(), count(js, JobStage.IN_PROGRESS), count(js, JobStage.ON_HOLD), count(js, JobStage.READY));
  }

  private int count(List<JobEntity> jobs, JobStage s) {
    return (int) jobs.stream().filter(j -> j.getStage() == s).count();
  }

  public record Creation(JobDTO job, boolean created) {
  }
}
