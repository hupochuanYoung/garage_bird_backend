package com.tothemoon.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.dashboard.DashboardDTO;
import com.tothemoon.dto.job.CreateJobDTO;
import com.tothemoon.dto.job.JobDTO;
import com.tothemoon.dto.job.JobDTO.JobItemDTO;
import com.tothemoon.dto.job.JobBoardDTO;
import com.tothemoon.dto.job.JobLookupDTO;
import com.tothemoon.dto.job.JobScheduleDTO;
import com.tothemoon.dto.job.JobStageDTO;
import com.tothemoon.entity.*;
import com.tothemoon.enums.*;
import com.tothemoon.mapper.CustomerMapper;
import com.tothemoon.mapper.JobMapper;
import com.tothemoon.mapper.QuoteMapper;
import com.tothemoon.mapper.VehicleMapper;
import com.tothemoon.repository.*;
import com.tothemoon.util.TextUtils;
import com.tothemoon.util.PricingCalculator;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.stream.Collectors;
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

  private List<JobItemEntity> items(long g, long id) {
    return jobItems.findByGarageIdAndJobIdOrderBySortOrderAscIdAsc(g, id);
  }

  private PricingCalculator.Summary price(List<JobItemEntity> lines) {
    return PricingCalculator.calculate(lines.stream().map(i -> new PricingCalculator.Input(
      i.getUnitPriceCents(), i.getQuantityHundredths(), i.getVatRateBp(), i.getStatus() == JobItemStatus.CANCELLED
    )).toList());
  }

  private JobDTO map(JobEntity job, boolean detail) {
    return map(job, items(job.getGarageId(), job.getId()), detail);
  }

  private JobDTO map(JobEntity job, List<JobItemEntity> lines, boolean detail) {
    return jm.toDto(job, lines, detail
      ? changes.findByGarageIdAndJobIdOrderByChangedAtAscIdAsc(job.getGarageId(), job.getId())
      : List.of(), detail, price(lines));
  }

  @Transactional(readOnly = true)
  public JobLookupDTO lookup(long garageId, JobLookupDTO.Field type, String input) {
    String term = switch (type) {
      case NAME -> input.trim().toLowerCase(Locale.ROOT);
      case PHONE -> input.replaceAll("[^0-9]", "").replaceFirst("^0(?=[1-9])", "");
      case REG_NUMBER -> TextUtils.normalizeReg(input);
    };
    require(term != null && !term.isEmpty() && term.length() <= 160, "Invalid lookup term");
    if (type == JobLookupDTO.Field.REG_NUMBER) {
      var matches = vehicles.searchByRegistration(garageId, term);
      var pairs = lookupPairs(garageId, matches.stream().map(VehicleEntity::getId).toList(), true);
      var contacts = customers.findByGarageIdAndIdInAndDeletedAtIsNull(garageId, relatedIds(pairs))
        .stream().collect(Collectors.toMap(CustomerEntity::getId, customer -> cm.toDto(customer, false)));
      return new JobLookupDTO(List.of(), matches.stream().map(vehicle -> new JobLookupDTO.VehicleMatch(
        vm.toDto(vehicle, null), related(pairs, vehicle.getId(), contacts))).toList());
    }

    var matches = type == JobLookupDTO.Field.NAME
      ? customers.searchByName(garageId, term) : customers.searchByPhone(garageId, term);
    var pairs = lookupPairs(garageId, matches.stream().map(CustomerEntity::getId).toList(), false);
    var cars = vehicles.findByGarageIdAndIdIn(garageId, relatedIds(pairs))
      .stream().filter(v -> v.getDeletedAt() == null).collect(Collectors.toMap(VehicleEntity::getId, vehicle -> vm.toDto(vehicle, null)));
    return new JobLookupDTO(matches.stream().map(customer -> new JobLookupDTO.CustomerMatch(
      cm.toDto(customer, false), related(pairs, customer.getId(), cars))).toList(), List.of());
  }

  private Map<Long, List<Long>> lookupPairs(long garageId, List<Long> ids, boolean byVehicle) {
    if (ids.isEmpty()) return Map.of();
    return jobs.findLookupPairs(garageId, ids, byVehicle).stream().collect(Collectors.groupingBy(
      JobRepository.LookupPair::getSourceId, Collectors.mapping(JobRepository.LookupPair::getRelatedId, Collectors.toList())));
  }

  private static List<Long> relatedIds(Map<Long, List<Long>> pairs) {
    return pairs.values().stream().flatMap(List::stream).distinct().toList();
  }

  private static <T> List<T> related(Map<Long, List<Long>> pairs, Long id, Map<Long, T> records) {
    return pairs.getOrDefault(id, List.of()).stream().map(records::get).filter(Objects::nonNull).toList();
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
    return new PageDTO<>(summaries(g, base.items()), p, size, base.totalElements(), base.totalPages());
  }

  @Transactional(readOnly = true)
  public JobBoardDTO board(long g, LocalDate date, LocalDate center) {
    var stages = EnumSet.of(JobStage.BOOKED, JobStage.IN_PROGRESS, JobStage.READY, JobStage.COLLECTED);
    var rows = jobs.findByGarageIdAndScheduledDateAndStageInOrderByIdDesc(g, date, stages);
    var counts = new TreeMap<LocalDate, Long>();
    for (var count : jobs.boardCounts(g, center.minusDays(10), center.plusDays(10), stages)) {
      counts.put(count.getBoardDate(), count.getTotal());
    }
    var board = new JobBoardDTO(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), counts);
    for (var job : summaries(g, rows)) {
      switch (job.stage()) {
        case BOOKED -> board.booked().add(job);
        case IN_PROGRESS -> board.inProgress().add(job);
        case READY -> board.ready().add(job);
        case COLLECTED -> board.collected().add(job);
        case CANCELLED -> { }
      }
    }
    return board;
  }

  private List<JobDTO> summaries(long g, List<JobEntity> rows) {
    if (rows.isEmpty()) return List.of();
    var ids = rows.stream().map(JobEntity::getId).toList();
    var grouped = jobItems.findByGarageIdAndJobIdInOrderBySortOrderAscIdAsc(g, ids).stream()
      .collect(java.util.stream.Collectors.groupingBy(JobItemEntity::getJobId));
    return rows.stream().map(j -> map(j, grouped.getOrDefault(j.getId(), List.of()), false)).toList();
  }

  private void log(JobEntity j, JobStage from, JobStage to, String actor, String note) {
    JobStatusChangeEntity jobStatusChange = new JobStatusChangeEntity();
    jobStatusChange.setGarageId(j.getGarageId());
    jobStatusChange.setJobId(j.getId());
    jobStatusChange.setFromStage(from);
    jobStatusChange.setToStage(to);
    jobStatusChange.setChangedBy(actor);
    jobStatusChange.setActorType("USER");
    jobStatusChange.setUserId(actor);
    jobStatusChange.setUserSnapshotJson(com.tothemoon.access.AuditContext.snapshot(actor));
    jobStatusChange.setNote(note);
    jobStatusChange.setChangedAt(Instant.now());
    changes.saveAndFlush(jobStatusChange);
  }

  private void overNote(JobEntity j, boolean over, String reason) {
    if (over && reason != null)
      j.setInternalNote(Objects.toString(j.getInternalNote(), "") + "\nOver capacity: " + reason);
  }

  private void prepareNewItem(GarageEntity garage, JobItemEntity item) {
    if (item.getServiceId() != null) {
      var service = catalog.getOrThrow(garage.getId(), item.getServiceId());
      conflict(Boolean.TRUE.equals(service.getActive()), "Service is inactive");
      item.capture(service);
      jm.applyServiceDefaults(item, service, PricingCalculator.cataloguePrice(service.getPricingType(), service.getDefaultPriceCents()));
    } else if (item.getItemType() == JobItemType.LABOUR && item.getUnit() == ItemUnit.HOUR) {
      var rate = garage.getLabourRateCents();
      if (rate != null) {
        conflict(item.getUnitPriceCents() == null || rate.equals(item.getUnitPriceCents()), "Labour rate changed. Refresh settings.");
        item.setUnitPriceCents(rate);
      }
    }
    itemCheck(item);
  }

  private void itemCheck(JobItemEntity x) {
    require(x.getDescription() != null && !x.getDescription().isBlank() && x.getQuantityHundredths() > 0, "Invalid item");
    require(x.getUnitPriceCents() == null || x.getUnitPriceCents() >= 0, "Price must be nonnegative");
    require(x.getVatRateBp() == null || x.getVatRateBp() >= 0, "Invalid VAT");
  }

  private void recordOdometer(JobEntity job, Integer value, OdometerUnit unit) {
    if (value == null && unit == null) return;
    if (value == null || unit == null || value < 0) {
      throw new ResponseStatusException(BAD_REQUEST, "Provide a non-negative odometer reading and its unit");
    }
    var vehicle = vehicles.getOrThrow(job.getGarageId(), job.getVehicleId());
    var previous = vehicle.getLastOdometerValue();
    if (previous != null && (vehicle.getLastOdometerUnit() != unit || value < previous)) {
      throw new ResponseStatusException(CONFLICT, "Mileage correction requires manual review");
    }
    job.setOdometerValue(value);
    job.setOdometerUnit(unit);
    vehicle.setLastOdometerValue(value);
    vehicle.setLastOdometerUnit(unit);
  }

  public Creation create(long g, CreateJobDTO in, String key, String actor, boolean overPermission) {
    GarageEntity garage = garages.lockOrThrow(g);
    String fingerprint;
    try {
      fingerprint = RequestQuoteService.hash(om.writeValueAsString(in));
    } catch (Exception e) {
      throw new IllegalArgumentException("Invalid job input");
    }
    String effectiveKey = key == null && in.requestId() != null ? "request:" + in.requestId() : key;
    if (effectiveKey != null && jobs.wasDeleted(g, effectiveKey)) {
      throw new BusinessConflict("JOB_DELETED", "This booking was deleted");
    }
    if (in.requestId() != null) {
      var existing = jobs.findByGarageIdAndRequestId(g, in.requestId());
      if (existing.isPresent()) {
        conflict(Objects.equals(existing.get().getCreationFingerprint(), fingerprint), "Request already converted");
        return new Creation(map(existing.get(), true), false);
      }
    } else require(key != null && !key.isBlank() && key.length() <= 128, "Idempotency-Key required");
    if (effectiveKey != null) {
      require(!effectiveKey.isBlank() && effectiveKey.length() <= 128, "Invalid Idempotency-Key");
      var existing = jobs.findByGarageIdAndIdempotencyKey(g, effectiveKey);
      if (existing.isPresent()) {
        conflict(Objects.equals(existing.get().getRequestId(), in.requestId()) && fingerprint.equals(existing.get().getCreationFingerprint()), "Idempotency-Key reused with different input");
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
    RequestEntity requestEntity = in.requestId() == null ? null : requests.getOrThrow(g, in.requestId());
    QuoteEntity acceptedQuote = in.acceptedQuoteId() == null ? null : quotes.getOrThrow(g, in.acceptedQuoteId());
    if (requestEntity != null) {
      conflict(requestEntity.isOpen(), "Request not open");
      if (acceptedQuote == null)
        conflict(!quotes.existsByGarageIdAndRequestIdAndStatus(g, requestEntity.getId(), QuoteStatus.ACCEPTED), "Use accepted quote");
      require(in.items() == null || in.items().isEmpty(), "Converted request items are copied");
    }
    if (acceptedQuote != null)
      conflict(requestEntity != null && Objects.equals(requestEntity.getId(), acceptedQuote.getRequestId()) && acceptedQuote.getStatus() == QuoteStatus.ACCEPTED, "Accepted quote mismatch");
    QuoteMapper.PublishedQuote published = null;
    if (acceptedQuote != null) {
      var version = quotes.revision(g, acceptedQuote.getId(), acceptedQuote.getRevision())
          .orElseThrow(() -> new ResponseStatusException(CONFLICT, "Missing accepted revision"));
      published = QuoteMapper.restore(version.getPayload());
      var currentIds = quoteItems.findByGarageIdAndQuoteIdOrderBySortOrderAscIdAsc(g, acceptedQuote.getId())
          .stream().map(QuoteItemEntity::getId).toList();
      conflict(published.revision() == acceptedQuote.getRevision()
          && Objects.equals(published.quoteNumber(), acceptedQuote.getQuoteNumber())
          && Objects.equals(published.currency(), acceptedQuote.getCurrency())
          && Objects.equals(published.pricing().subtotalCents(), acceptedQuote.getSubtotalCents())
          && Objects.equals(published.pricing().vatTotalCents(), acceptedQuote.getVatTotalCents())
          && Objects.equals(published.pricing().totalCents(), acceptedQuote.getTotalCents())
          && currentIds.equals(published.items().stream().map(item -> item.id()).toList()),
          "Accepted quote revision mismatch");
    }
    require(in.customerId() == null || in.confirmNewCustomer() == null, "Confirmation is only for a new customer");
    CustomerEntity customer = in.customerId() != null
        ? customers.findByGarageIdAndId(g, in.customerId()).orElseThrow(com.tothemoon.util.Preconditions::missing)
        : profiles.resolveCustomer(g, in.newCustomer(), yes(in.confirmNewCustomer()));
    conflict(customer.getDeletedAt() == null, "Customer is deleted");
    var changes = in.customerChanges();
    if (changes != null) {
      require(in.customerId() != null, "Customer changes require an existing customer");
      cm.applyContactChanges(customer, changes);
      require(customer.getName() != null || customer.getPhone() != null || customer.getEmail() != null, "Customer identity required");
    }
    require(in.newVehicle() == null || in.newVehicle().customers() == null, "Manage vehicle links separately");
    VehicleEntity vehicle = in.vehicleId() != null ? vehicles.getOrThrow(g, in.vehicleId()) : profiles.createVehicle(g, in.newVehicle());
    profiles.linkForIntake(g, customer.getId(), vehicle.getId(), in.linkVehicle(), in.relationship());
    JobEntity job = new JobEntity();
    job.setGarageSnapshotJson(Snapshots.garage(garage, Instant.now()));
    job.setGarageId(g);
    job.setCustomerId(customer.getId());
    job.setVehicleId(vehicle.getId());
    job.setRequestId(requestEntity == null ? null : requestEntity.getId());
    job.setQuoteId(acceptedQuote == null ? null : acceptedQuote.getId());
    job.setQuotedRevision(acceptedQuote == null ? null : acceptedQuote.getRevision());
    job.setCustomerSnapshotJson(cm.toSnapshotJson(customer, Instant.now()));
    job.setVehicleSnapshotJson(vm.toSnapshotJson(vehicle, Instant.now()));
    job.setJobNumber(String.format(Locale.ROOT, "J-%04d", garage.getLastJobSequence() + 1));
    garage.setLastJobSequence(garage.getLastJobSequence() + 1);
    job.setSource(requestEntity != null ? requestEntity.getSource() : booking ? RequestSource.PHONE : RequestSource.WALK_IN);
    job.setStage(booking ? JobStage.BOOKED : JobStage.IN_PROGRESS);
    job.setScheduledDate(in.scheduledDate());
    job.setScheduledBucket(in.scheduledBucket());
    job.setEstimatedMinutes(in.estimatedMinutes());
    job.setCurrency(published == null ? garage.getCurrency() : published.currency());
    job.setCustomerNote(in.customerNote());
    job.setInternalNote(in.internalNote());
    job.setIdempotencyKey(effectiveKey);
    job.setCreationFingerprint(fingerprint);
    overNote(job, over, in.overCapacityReason());
    jobs.saveAndFlush(job);
    int order = 0;
    if (published != null) {
      for (var sourceItem : published.items()) {
        var jobItem = new JobItemEntity();
        jobItem.setGarageId(g);
        jobItem.setJobId(job.getId());
        jobItem.setQuoteItemId(sourceItem.id());
        jobItem.setServiceId(sourceItem.serviceId());
        jobItem.setDescription(sourceItem.description());
        jobItem.setServiceName(sourceItem.serviceName());
        jobItem.setServiceCategory(sourceItem.serviceCategory() == null ? null : sourceItem.serviceCategory().name());
        jobItem.setPricingType(sourceItem.pricingType() == null ? null : sourceItem.pricingType().name());
        jobItem.setEstimatedMinutes(sourceItem.estimatedMinutes());
        jobItem.setQuantityHundredths(sourceItem.quantityHundredths());
        jobItem.setUnit(sourceItem.unit());
        jobItem.setUnitPriceCents(sourceItem.unitPriceCents());
        jobItem.setVatRateBp(sourceItem.vatRateBp());
        jobItem.setSortOrder(order++);
        jobItems.saveAndFlush(jobItem);
      }
    } else if (requestEntity != null) {
      for (var sourceItem : requestItems.findByGarageIdAndRequestIdOrderBySortOrderAscIdAsc(g, requestEntity.getId())) {
        var jobItem = new JobItemEntity();
        jobItem.setGarageId(g);
        jobItem.setJobId(job.getId());
        jobItem.setServiceId(sourceItem.getServiceId());
        jobItem.setDescription(sourceItem.getDescription());
        jobItem.setServiceName(sourceItem.getServiceName());
        jobItem.setServiceCategory(sourceItem.getServiceCategory());
        jobItem.setPricingType(sourceItem.getPricingType());
        jobItem.setEstimatedMinutes(sourceItem.getEstimatedMinutes());
        jobItem.setQuantityHundredths(sourceItem.getQuantityHundredths());
        jobItem.setSortOrder(order++);
        if (sourceItem.getServiceId() != null) {
          var svc = catalog.getOrThrow(g, sourceItem.getServiceId());
          jm.applyServiceDefaults(jobItem, svc, PricingCalculator.cataloguePrice(svc.getPricingType(), svc.getDefaultPriceCents()));
        }
        if (sourceItem.getUnit() != null) jobItem.setUnit(sourceItem.getUnit());
        jobItems.saveAndFlush(jobItem);
      }
      if (order == 0 && requestEntity.getCustomerNote() != null) {
        var jobItem = new JobItemEntity();
        jobItem.setGarageId(g);
        jobItem.setJobId(job.getId());
        jobItem.setDescription(requestEntity.getCustomerNote());
        jobItem.setSortOrder(order++);
        jobItems.saveAndFlush(jobItem);
      }
    } else {
      require(in.items() != null && !in.items().isEmpty(), "Job items required");
      for (var sourceItem : in.items()) {
        require(sourceItem.id() == null, "New job items cannot include an ID");
        var jobItem = jm.fromItemInput(g, job.getId(), sourceItem, order++);
        prepareNewItem(garage, jobItem);
        jobItems.saveAndFlush(jobItem);
      }
    }
    recordOdometer(job, in.odometerValue(), in.odometerUnit());
    if (requestEntity != null) {
      requestEntity.setCustomerId(customer.getId());
      requestEntity.setVehicleId(vehicle.getId());
      quotes.findByGarageIdAndRequestId(g, requestEntity.getId())
        .filter(quote -> quote.getStatus() == QuoteStatus.DRAFT || quote.getStatus() == QuoteStatus.PUBLISHED)
        .ifPresent(quote -> quote.cancel("CONVERTED"));
      requestEntity.setStatus(RequestStatus.CONVERTED);
    }
    log(job, null, job.getStage(), actor, over ? in.overCapacityReason() : null);
    return new Creation(map(job, true), true);
  }

  public JobDTO update(long garageId, long jobId, JobDTO patch) {
    var garage = garages.lockOrThrow(garageId);
    var job = jobs.getOrThrow(garageId, jobId);
    if (job.getStage() == JobStage.COLLECTED) {
      throw new ResponseStatusException(CONFLICT, "Collected job is read-only");
    }
    if (patch.items() != null) {
      if (job.getStage() == JobStage.CANCELLED) {
        throw new ResponseStatusException(CONFLICT, "Cancelled job items are read-only");
      }
      if (patch.itemsVersion() != null && patch.itemsVersion() != job.getItemsVersion()) {
        throw new ResponseStatusException(CONFLICT, "Job items changed. Reload the job before saving.");
      }
      syncItems(job, garage, patch.items());
      job.setItemsVersion(job.getItemsVersion() + 1);
    }
    recordOdometer(job, patch.odometerValue(), patch.odometerUnit());
    if (patch.estimatedMinutes() != null) job.setEstimatedMinutes(patch.estimatedMinutes());
    if (patch.customerNote() != null) job.setCustomerNote(TextUtils.trimToNull(patch.customerNote()));
    if (patch.internalNote() != null) job.setInternalNote(TextUtils.trimToNull(patch.internalNote()));
    return map(job, true);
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

  public JobDTO stage(long garageId, long jobId, JobStageDTO input, String actor, boolean isAdmin) {
    var garage = garages.lockOrThrow(garageId);
    var job = jobs.getOrThrow(garageId, jobId);
    var from = job.getStage();
    var target = input.targetStage();
    if (from == target) return map(job, true);

    if (from == JobStage.CANCELLED) {
      validateRestoreCapacity(garage, job, input, isAdmin);
      job.setCancellationReason(null);
    }

    var lines = items(garageId, jobId);
    var pricing = price(lines);
    switch (target) {
      case BOOKED -> {
        if (job.getScheduledDate() == null || job.getScheduledBucket() == null) {
          throw new ResponseStatusException(BAD_REQUEST, "Date and bucket required");
        }
        job.setFinalPriceCents(null);
      }
      case IN_PROGRESS, READY -> job.setFinalPriceCents(null);
      case COLLECTED -> confirmPricing(job, lines, pricing);
      case CANCELLED -> cancelJob(job, input.reason());
    }

    if (target != JobStage.COLLECTED) {
      job.setSubtotalCents(null);
      job.setVatTotalCents(null);
    }
    job.setStage(target);
    log(job, from, target, actor, input.reason());
    var timeline = changes.findByGarageIdAndJobIdOrderByChangedAtAscIdAsc(garageId, jobId);
    if (target == JobStage.COLLECTED) {
      recordServiceDate(garage, job, lines, timeline);
    }
    return jm.toDto(job, lines, timeline, true, pricing);
  }

  private void validateRestoreCapacity(GarageEntity garage, JobEntity job, JobStageDTO input, boolean isAdmin) {
    if (job.getScheduledDate() == null) return; // Walk-ins never reserved a slot.
    long used = jobs.countCapacityUsed(garage.getId(), job.getScheduledDate(), List.of(JobStage.CANCELLED));
    if (used < garage.getMaxDailyCapacity()) return;

    String reason = TextUtils.trimToNull(input.overCapacityReason());
    if (!isAdmin || !yes(input.allowOverCapacity()) || reason == null) {
      throw new ResponseStatusException(CONFLICT, "No appointment capacity");
    }
    overNote(job, true, reason);
  }

  private void cancelJob(JobEntity job, String reason) {
    String note = TextUtils.trimToNull(reason);
    if (note == null) throw new ResponseStatusException(BAD_REQUEST, "Reason required");
    job.setCancellationReason(note);
    job.setFinalPriceCents(null);
  }

  private void confirmPricing(JobEntity job, List<JobItemEntity> lines, PricingCalculator.Summary pricing) {
    boolean unfinished = lines.stream().anyMatch(line ->
      line.getStatus() != JobItemStatus.CANCELLED && line.getStatus() != JobItemStatus.COMPLETED);
    if (unfinished || pricing.priceIncomplete() || lines.stream().noneMatch(l -> l.getStatus() == JobItemStatus.COMPLETED)) {
      throw new ResponseStatusException(CONFLICT, "Complete and price all active items");
    }
    job.setSubtotalCents(pricing.subtotalCents());
    job.setVatTotalCents(pricing.vatTotalCents());
    job.setFinalPriceCents(pricing.totalCents());
  }

  private void recordServiceDate(GarageEntity garage, JobEntity job, List<JobItemEntity> lines,
                                 List<JobStatusChangeEntity> timeline) {
    boolean servicing = lines.stream().anyMatch(line -> line.getStatus() == JobItemStatus.COMPLETED
        && ServiceCategory.SERVICING.name().equals(line.getServiceCategory()));
    if (!servicing) return;

    // Moving the card back and forth must not advance the vehicle's service date.
    var firstCollection = timeline.stream().filter(event -> event.getToStage() == JobStage.COLLECTED)
      .findFirst().orElseThrow().getChangedAt();
    var date = firstCollection.atZone(ZoneId.of(garage.getTimezone())).toLocalDate();
    var vehicle = vehicles.getOrThrow(garage.getId(), job.getVehicleId());
    if (vehicle.getLastServiceDate() == null || date.isAfter(vehicle.getLastServiceDate())) {
      vehicle.setLastServiceDate(date);
    }
  }

  private void syncItems(JobEntity job, GarageEntity garage, List<JobItemDTO> submitted) {
    var remaining = new HashMap<Long, JobItemEntity>();
    for (var item : items(garage.getId(), job.getId())) {
      remaining.put(item.getId(), item);
    }

    var seen = new HashSet<Long>();
    int order = 0;
    for (var input : submitted) {
      if (input == null) throw new ResponseStatusException(BAD_REQUEST, "Job item required");
      if (input.id() == null) {
        var added = jm.fromItemInput(garage.getId(), job.getId(), input, order++);
        prepareNewItem(garage, added);
        jobItems.saveAndFlush(added);
        continue;
      }

      if (!seen.add(input.id())) throw new ResponseStatusException(BAD_REQUEST, "Duplicate job item ID");
      var item = remaining.remove(input.id());
      if (item == null) throw missing();
      if (item.getStatus() == JobItemStatus.CANCELLED) {
        if (input.status() != null && input.status() != JobItemStatus.CANCELLED) {
          throw new ResponseStatusException(CONFLICT, "Cancelled item cannot be restored");
        }
      } else {
        patchItem(item, input);
      }
      item.setSortOrder(order++);
    }
    for (var omitted : remaining.values()) {
      if (omitted.getStatus() == JobItemStatus.CANCELLED) continue;
      conflict(omitted.getStatus() == JobItemStatus.PENDING, "Cannot remove started work");
      omitted.setDeletedAt(Instant.now());
    }
  }

  private void patchItem(JobItemEntity item, JobItemDTO patch) {
    if ((patch.serviceId() != null && !patch.serviceId().equals(item.getServiceId()))
        || (patch.itemType() != null && patch.itemType() != item.getItemType())
        || (patch.unit() != null && patch.unit() != item.getUnit())) {
      throw new ResponseStatusException(BAD_REQUEST, "Replace the item to change its service, type or unit");
    }
    if (patch.unitPriceCents() != null) {
      if (item.getItemType() == JobItemType.LABOUR && item.getUnit() == ItemUnit.HOUR
          && item.getUnitPriceCents() != null && !patch.unitPriceCents().equals(item.getUnitPriceCents())) {
        throw new ResponseStatusException(CONFLICT, "Hourly labour rate is fixed for this item");
      }
      item.setUnitPriceCents(patch.unitPriceCents());
    }
    if (patch.description() != null) item.setDescription(TextUtils.trimToNull(patch.description()));
    if (patch.quantityHundredths() != null) item.setQuantityHundredths(patch.quantityHundredths());
    if (patch.vatRateBp() != null) item.setVatRateBp(patch.vatRateBp());
    if (patch.note() != null) item.setNote(TextUtils.trimToNull(patch.note()));
    if (patch.status() != null) item.setStatus(patch.status());
    itemCheck(item);
  }

  public DashboardDTO dashboard(long g) {
    var garage = garages.getOrThrow(g);
    var today = LocalDate.now(ZoneId.of(garage.getTimezone()));
    var rs = requests.findAllByGarageIdOrderByIdAsc(g);
    var qs = quotes.findAllByGarageIdOrderByIdAsc(g);
    var js = jobs.findAllByGarageIdOrderByIdAsc(g);
    var appointments = js.stream().filter(j -> j.getScheduledDate() != null
      && j.getStage() != JobStage.CANCELLED).toList();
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
      count(js, JobStage.IN_PROGRESS), count(js, JobStage.READY));
  }

  private int count(List<JobEntity> jobs, JobStage s) {
    return (int) jobs.stream().filter(j -> j.getStage() == s).count();
  }

  public record Creation(JobDTO job, boolean created) {
  }

  public void deleteJobs(long g, List<Long> ids) {
    validateDeletionIds(ids);
    garages.lockOrThrow(g);
    var rows = jobs.lockForDeletion(g, ids);
    validateDeletionTargets(ids, rows);
    var reasons = new HashMap<Long, String>();
    var initial = new HashSet<>(jobs.idsWithOnlyInitialBooking(g, ids));
    var touched = new HashSet<>(jobs.idsWithNonPendingItems(g, ids));
    for (var job : rows) {
      if (job.getStage() != JobStage.BOOKED || job.getRequestId() != null || job.getQuoteId() != null
          || job.getIdempotencyKey() == null || job.getFinalPriceCents() != null) {
        reasons.put(job.getId(), "INVALID_STATE");
      } else if (!initial.contains(job.getId()) || touched.contains(job.getId())) {
        reasons.put(job.getId(), "WORK_STARTED");
      }
    }
    validateDeletionConflicts(reasons);
    Instant now = Instant.now();
    rows.forEach(row -> row.setDeletedAt(now));
  }
}
