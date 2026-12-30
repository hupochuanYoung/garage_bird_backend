package com.tothemoon;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tothemoon.dto.dashboard.DashboardDTO;
import com.tothemoon.entity.GarageEntity;
import com.tothemoon.entity.JobEntity;
import com.tothemoon.entity.JobItemEntity;
import com.tothemoon.entity.QuoteEntity;
import com.tothemoon.entity.RequestEntity;
import com.tothemoon.enums.JobStage;
import com.tothemoon.enums.JobItemStatus;
import com.tothemoon.entity.VehicleEntity;
import com.tothemoon.entity.JobStatusChangeEntity;
import com.tothemoon.entity.GarageServiceEntity;
import com.tothemoon.enums.ServiceCategory;
import com.tothemoon.repository.GarageServiceRepository;
import com.tothemoon.repository.VehicleRepository;
import com.tothemoon.dto.job.JobDTO;
import org.springframework.web.server.ResponseStatusException;
import com.tothemoon.enums.BookingBucket;
import com.tothemoon.dto.job.JobStageDTO;
import com.tothemoon.repository.JobStatusChangeRepository;
import com.tothemoon.enums.QuoteStatus;
import com.tothemoon.enums.RequestStatus;
import com.tothemoon.enums.RequestType;
import com.tothemoon.repository.GarageRepository;
import com.tothemoon.repository.JobRepository;
import com.tothemoon.repository.JobItemRepository;
import com.tothemoon.mapper.JobMapper;
import com.tothemoon.mapper.SnapshotMapper;
import com.tothemoon.repository.QuoteRepository;
import com.tothemoon.repository.RequestRepository;
import com.tothemoon.service.JobService;
import junit.framework.TestCase;

import java.lang.reflect.Proxy;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public class DashboardTest extends TestCase {
  private static final long GARAGE_ID = 7L;
  private final GarageEntity garage = new GarageEntity();
  private final List<JobEntity> jobs = new ArrayList<>();
  private final List<RequestEntity> requests = new ArrayList<>();
  private final List<QuoteEntity> quotes = new ArrayList<>();
  private final List<JobItemEntity> lines = new ArrayList<>();
  private final VehicleEntity vehicle = new VehicleEntity();
  private final List<JobStatusChangeEntity> timeline = new ArrayList<>();
  private JobService service;

  @Override
  protected void setUp() {
    garage.setId(GARAGE_ID);
    garage.setTimezone("Europe/Dublin");
    service = new JobService(repository(GarageRepository.class), repository(JobRepository.class),
      repository(JobItemRepository.class), repository(JobStatusChangeRepository.class), null,
      repository(VehicleRepository.class), repository(GarageServiceRepository.class), repository(RequestRepository.class), null,
      repository(QuoteRepository.class), null, null, null, new JobMapper(new SnapshotMapper()), null, null, null);
  }

  private <T> T repository(Class<T> type) {
    return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
      (proxy, method, args) -> {
        if (type == JobItemRepository.class && method.getName().equals("saveAndFlush")) {
          var line = (JobItemEntity) args[0];
          assertEquals(Long.valueOf(GARAGE_ID), line.getGarageId());
          line.setId(100L + lines.size());
          lines.add(line);
          return line;
        }
        if (type == JobStatusChangeRepository.class && method.getName().equals("saveAndFlush")) {
          timeline.add((JobStatusChangeEntity) args[0]);
          return args[0];
        }
        assertEquals("Every dashboard read must be scoped to the requested garage", GARAGE_ID, ((Long) args[0]).longValue());
        if (type == JobStatusChangeRepository.class) return timeline;
        if (type == VehicleRepository.class) return vehicle;
        if (type == GarageServiceRepository.class) {
          var service = new GarageServiceEntity();
          service.setCategory(ServiceCategory.SERVICING);
          return List.of(service);
        }
        if (method.getName().equals("countCapacityUsed")) return 1L;
        if (method.getName().equals("lockOrThrow")) return garage;
        if (method.getName().equals("lockForDeletion")) return jobs;
        if (method.getName().equals("idsWithOnlyInitialBooking")) return List.of(42L);
        if (method.getName().equals("idsWithNonPendingItems")) return List.of();
        if (type == JobRepository.class && method.getName().equals("getOrThrow"))
          return jobs.stream().filter(j -> args[1].equals(j.getId())).findFirst().orElseThrow();
        if (method.getName().equals("findByGarageIdAndScheduledDateAndStageInOrderByIdDesc")) {
          var stages = (java.util.Collection<?>) args[2];
          return jobs.stream().filter(j -> args[1].equals(j.getScheduledDate()) && stages.contains(j.getStage())).toList();
        }
        if (method.getName().equals("boardCounts")) return List.of();
        if (type == JobItemRepository.class) return lines.stream().filter(l -> l.getDeletedAt() == null).toList();
        if (type == GarageRepository.class && method.getName().equals("getOrThrow")) return garage;
        if (method.getName().equals("findAllByGarageIdOrderByIdAsc")) {
          if (type == JobRepository.class) return jobs;
          if (type == RequestRepository.class) return requests;
          if (type == QuoteRepository.class) return quotes;
        }
        throw new AssertionError(method);
      }));
  }

  private JobEntity job(JobStage stage, LocalDate date) {
    var job = new JobEntity();
    job.setGarageId(GARAGE_ID);
    job.setStage(stage);
    job.setScheduledDate(date);
    jobs.add(job);
    return job;
  }

  private void request(long id, RequestType type, RequestStatus status) {
    var request = new RequestEntity();
    request.setId(id);
    request.setGarageId(GARAGE_ID);
    request.setType(type);
    request.setStatus(status);
    requests.add(request);
  }

  private void quote(long requestId, QuoteStatus status, Instant expiry) {
    var quote = new QuoteEntity();
    quote.setGarageId(GARAGE_ID);
    quote.setRequestId(requestId);
    quote.setStatus(status);
    quote.setValidUntil(expiry);
    quotes.add(quote);
  }

  public void testBoardKeepsEveryJobAndOriginalStageForOneDay() {
    var day = LocalDate.of(2026, 12, 21);
    for (long i = 1; i <= 101; i++) job(JobStage.BOOKED, day).setId(i);
    for (var stage : JobStage.values()) job(stage, day).setId(200L + stage.ordinal());
    job(JobStage.READY, day.plusDays(1)).setId(300L);
    var board = service.board(GARAGE_ID, day, day);
    assertEquals(102, board.booked().size());
    assertEquals(1, board.inProgress().size());
    assertEquals(1, board.ready().size());
    assertEquals(1, board.collected().size());
    assertTrue(service.board(GARAGE_ID, day.minusDays(1), day).booked().isEmpty());
  }

  private JobDTO patchJob(String json) throws Exception {
    return service.update(GARAGE_ID, 42L, new ObjectMapper().readValue(json, JobDTO.class));
  }

  public void testCombinedJobPatchPreservesUnspecifiedFields() throws Exception {
    var job = job(JobStage.READY, LocalDate.now());
    job.setId(42L);
    job.setCustomerNote("Keep");
    var line = new JobItemEntity();
    line.setId(12L);
    line.setServiceId(8L);
    var catalogService = new GarageServiceEntity();
    catalogService.setName("Full Service");
    catalogService.setCategory(ServiceCategory.SERVICING);
    line.capture(catalogService);
    line.setQuoteItemId(50L);
    line.setDescription("Rear tyre");
    line.setQuantityHundredths(200);
    line.setVatRateBp(2300);
    line.setNote("Original");
    line.setStatus(JobItemStatus.IN_PROGRESS);
    lines.add(line);
    var saved = patchJob("""
      {"internalNote":"Call customer","stage":"COLLECTED","finalPriceCents":1,
       "items":[{"id":12,"unitPriceCents":7500,"lineTotalCents":1},
                {"description":"Valve","unitPriceCents":500,"vatRateBp":1350}]}
      """);
    assertEquals("Call customer", saved.internalNote());
    assertEquals("Keep", saved.customerNote());
    assertEquals(JobStage.READY, saved.stage());
    assertNull(saved.finalPriceCents());
    assertEquals("Original", line.getNote());
    assertEquals(JobItemStatus.IN_PROGRESS, line.getStatus());
    assertEquals(Long.valueOf(8), line.getServiceId());
    assertEquals(Integer.valueOf(200), line.getQuantityHundredths());
    assertEquals(Integer.valueOf(2300), line.getVatRateBp());
    assertEquals(Long.valueOf(15500), saved.pricing().totalCents());
    assertEquals(Long.valueOf(50), line.getQuoteItemId());
    assertEquals(Long.valueOf(1), saved.itemsVersion());
    assertEquals(2, patchJob("{\"internalNote\":\"Changed\"}").items().size());
    assertEquals(2, patchJob("{\"items\":null}").items().size());
    var retained = patchJob("""
      {"itemsVersion":1,"items":[{"id":12}]}
      """);
    assertEquals(1, retained.items().size());
    assertEquals(Long.valueOf(12), retained.items().get(0).id());
    assertEquals(Long.valueOf(15000), retained.pricing().totalCents());
    assertNotNull(lines.get(1).getDeletedAt());
    assertEquals(JobItemStatus.PENDING, lines.get(1).getStatus());
    try {
      patchJob("{\"itemsVersion\":2,\"items\":[]}");
      fail("Must not silently remove work in progress");
    } catch (ResponseStatusException e) {
      assertEquals(409, e.getStatusCode().value());
    }
    assertNull(line.getDeletedAt());
  }

  public void testDuplicateAndStaleItemListsCannotDeleteOtherCharges() throws Exception {
    var job = job(JobStage.READY, LocalDate.now());
    job.setId(42L);
    var line = new JobItemEntity();
    line.setId(12L);
    line.setDescription("Alignment");
    lines.add(line);
    job.setItemsVersion(2);
    try {
      patchJob("""
        {"itemsVersion":1,"items":[]}
        """);
      fail("Stale list");
    } catch (ResponseStatusException ex) {
      assertEquals(409, ex.getStatusCode().value());
    }
    try {
      patchJob("""
        {"itemsVersion":2,"items":[{"id":12},{"id":12}]}
        """);
      fail("Duplicate ID");
    } catch (ResponseStatusException ex) {
      assertEquals(400, ex.getStatusCode().value());
    }
    assertEquals(1, lines.size());
    assertEquals(2L, job.getItemsVersion());
  }

  public void testStatusOnlyPatchPreservesChargesAndCancellationHistory() throws Exception {
    job(JobStage.READY, LocalDate.now()).setId(42L);
    var line = new JobItemEntity();
    line.setId(12L);
    line.setDescription("Alignment");
    line.setUnitPriceCents(6000L);
    line.setQuantityHundredths(150);
    line.setVatRateBp(1350);
    lines.add(line);
    var saved = patchJob("""
      {"items":[{"id":12,"status":"COMPLETED"}]}
      """);
    assertEquals(JobItemStatus.COMPLETED, saved.items().get(0).status());
    assertEquals(Long.valueOf(9000), saved.pricing().totalCents());
    assertEquals(Integer.valueOf(1350), line.getVatRateBp());
    var cancelled = patchJob("""
      {"items":[{"id":12,"status":"CANCELLED","note":"Not required"}]}
      """);
    assertEquals(JobItemStatus.CANCELLED, cancelled.items().get(0).status());
    assertEquals("Not required", cancelled.items().get(0).note());
    assertNull(cancelled.pricing().totalCents());
  }

  public void testPatchOnlyAcceptsItemsOfThisJob() throws Exception {
    job(JobStage.BOOKED, LocalDate.now()).setId(42L);
    try {
      patchJob("""
        {"items":[{"id":99,"quantityHundredths":100}]}
        """);
      fail("Unknown job item");
    } catch (ResponseStatusException ex) {
      assertEquals(404, ex.getStatusCode().value());
    }
  }

  public void testHourlyLabourUsesGarageRateAndExplicitQuantity() throws Exception {
    garage.setLabourRateCents(6000L);
    var repair = job(JobStage.IN_PROGRESS, LocalDate.now());
    repair.setId(42L);
    repair.setEstimatedMinutes(240);
    String labour = """
      {"items":[{"description":"Labour","itemType":"LABOUR",
                 "unit":"HOUR","quantityHundredths":150,"vatRateBp":1350}]}
      """;
    var saved = patchJob(labour);
    assertEquals(Long.valueOf(9000), saved.pricing().totalCents());
    move(JobStage.READY);
    garage.setLabourRateCents(7500L);
    var updated = patchJob(labour.replace("[{", "[{\"id\":100},{"));
    assertEquals(Long.valueOf(6000), updated.items().get(0).unitPriceCents());
    assertEquals(Long.valueOf(7500), updated.items().get(1).unitPriceCents());
    assertEquals(Long.valueOf(20250), updated.pricing().totalCents());
    var changed = patchJob("""
      {"items":[{"id":100,"quantityHundredths":200},{"id":101}]}
      """);
    assertEquals(Long.valueOf(23250), changed.pricing().totalCents());
    try {
      patchJob("""
        {"items":[{"id":100,"unitPriceCents":100},{"id":101}]}
        """);
      fail("Hourly price must stay fixed");
    } catch (ResponseStatusException ex) {
      assertEquals(409, ex.getStatusCode().value());
    }
  }

  public void testEmptyGarageReturnsZeroCounts() {
    assertEquals(new DashboardDTO(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0), service.dashboard(GARAGE_ID));
  }

  public void testArrivalsAndWorkshopStagesAreSeparate() {
    var today = LocalDate.now(ZoneId.of(garage.getTimezone()));
    job(JobStage.BOOKED, today);
    job(JobStage.BOOKED, today);
    job(JobStage.BOOKED, today.plusDays(1));
    job(JobStage.BOOKED, today.minusDays(1));
    job(JobStage.BOOKED, today.minusDays(5));
    job(JobStage.BOOKED, today.plusDays(2));
    job(JobStage.IN_PROGRESS, today);
    job(JobStage.IN_PROGRESS, null); // Direct arrivals have no appointment date.
    job(JobStage.IN_PROGRESS, today.minusDays(1));
    job(JobStage.IN_PROGRESS, today.plusDays(1));
    job(JobStage.READY, today);
    for (var stage : List.of(JobStage.COLLECTED, JobStage.CANCELLED)) {
      job(stage, today.minusDays(1));
      job(stage, today);
      job(stage, today.plusDays(1));
    }

    var dashboard = service.dashboard(GARAGE_ID);
    assertEquals(new DashboardDTO(0, 0, 0, 0, 5, 3, 4, 2, 2, 4, 1), dashboard);
    assertEquals(dashboard.todayExpectedArrivalCount() + dashboard.overdueArrivalCount(), dashboard.notCheckedInCount());
    var json = new ObjectMapper().valueToTree(dashboard);
    assertEquals(5, json.path("todayBookingCount").asInt());
    assertEquals(3, json.path("tomorrowBookingCount").asInt());
    assertEquals(4, json.path("notCheckedInCount").asInt());
    assertEquals(2, json.path("todayExpectedArrivalCount").asInt());
    assertEquals(2, json.path("overdueArrivalCount").asInt());
    assertEquals(4, json.path("inProgressCount").asInt());
    assertFalse(json.has("tomorrowExpectedArrivalCount"));
  }

  private JobDTO move(JobStage target) {
    return service.stage(GARAGE_ID, 42L, new JobStageDTO(target, "Reason", null, null), "staff", false);
  }

  public void testReadyAcceptsPendingChargesButCollectionRequiresCompletePricing() {
    var job = job(JobStage.IN_PROGRESS, LocalDate.now());
    job.setId(42L);
    var line = new JobItemEntity();
    line.setDescription("Alignment");
    lines.add(line);
    var ready = move(JobStage.READY);
    assertNull(ready.finalPriceCents());
    assertTrue(ready.pricing().priceIncomplete());
    line.setStatus(JobItemStatus.COMPLETED);
    for (var price : new Long[]{null, 10000L}) {
      line.setUnitPriceCents(price);
      try {
        move(JobStage.COLLECTED);
        fail("Missing price or VAT");
      } catch (ResponseStatusException ex) {
        assertEquals(409, ex.getStatusCode().value());
        assertEquals(JobStage.READY, job.getStage());
      }
    }
    line.setVatRateBp(1350);
    assertEquals(Long.valueOf(10000), move(JobStage.COLLECTED).finalPriceCents());
  }

  public void testDirectCollectionAndRepricingAfterReopening() {
    garage.setMaxDailyCapacity(1);
    var job = job(JobStage.BOOKED, LocalDate.now());
    job.setId(42L);
    var line = new JobItemEntity();
    line.setDescription("Service");
    line.setUnitPriceCents(12300L);
    line.setVatRateBp(2300);
    line.setServiceId(8L);
    var catalogService = new GarageServiceEntity();
    catalogService.setName("Full Service");
    catalogService.setCategory(ServiceCategory.SERVICING);
    line.capture(catalogService);
    lines.add(line);
    try {
      move(JobStage.COLLECTED);
      fail("Cannot collect unfinished work");
    } catch (ResponseStatusException ex) {
      assertEquals(409, ex.getStatusCode().value());
      assertTrue(timeline.isEmpty());
    }
    line.setStatus(JobItemStatus.COMPLETED);
    assertEquals(Long.valueOf(12300), move(JobStage.COLLECTED).finalPriceCents());
    var collected = move(JobStage.COLLECTED);
    assertEquals(Long.valueOf(10000), job.getSubtotalCents());
    assertEquals(Long.valueOf(2300), job.getVatTotalCents());
    assertEquals(1, timeline.size());
    assertEquals("USER", timeline.get(0).getActorType());
    assertEquals("staff", timeline.get(0).getUserId());
    assertNotNull(vehicle.getLastServiceDate());
    try {
      service.update(GARAGE_ID, 42L, collected);
      fail("Collected charges must be locked");
    } catch (ResponseStatusException ex) {
      assertEquals(409, ex.getStatusCode().value());
    }
    assertNull(move(JobStage.READY).finalPriceCents());
    assertNull(job.getSubtotalCents());
    assertNull(job.getVatTotalCents());
    line.setUnitPriceCents(15000L);
    assertEquals(Long.valueOf(15000), move(JobStage.COLLECTED).finalPriceCents());
    assertNull(move(JobStage.CANCELLED).finalPriceCents());
    try {
      move(JobStage.IN_PROGRESS);
      fail("Restoring a scheduled job must recheck capacity");
    } catch (ResponseStatusException ex) {
      assertEquals(409, ex.getStatusCode().value());
      assertEquals(JobStage.CANCELLED, job.getStage());
    }
  }

  public void testOdometerIsEditedSeparatelyFromStage() throws Exception {
    var job = job(JobStage.BOOKED, LocalDate.now());
    job.setId(42L);
    var mapper = new ObjectMapper();
    var patch = mapper.readValue("{\"odometerValue\":12345,\"odometerUnit\":\"KM\"}", JobDTO.class);
    service.update(GARAGE_ID, 42L, patch);
    assertEquals(Integer.valueOf(12345), vehicle.getLastOdometerValue());
    assertEquals(Integer.valueOf(12345), move(JobStage.IN_PROGRESS).odometerValue());
    try {
      service.update(GARAGE_ID, 42L, mapper.readValue("{\"odometerValue\":12,\"odometerUnit\":\"KM\"}", JobDTO.class));
      fail("Cannot roll back mileage");
    } catch (ResponseStatusException ex) {
      assertEquals(409, ex.getStatusCode().value());
    }
  }

  public void testBoardMoveBackToBookedKeepsExpiredSlotWithoutRebooking() {
    var yesterday = LocalDate.now(ZoneId.of(garage.getTimezone())).minusDays(1);
    var appointment = job(JobStage.IN_PROGRESS, yesterday);
    appointment.setId(42L);
    appointment.setScheduledBucket(BookingBucket.MORNING);
    var input = new JobStageDTO(JobStage.BOOKED, null, "Board move", true);
    service.stage(GARAGE_ID, 42L, input, "staff", false);
    assertEquals(JobStage.BOOKED, appointment.getStage());
    assertEquals(yesterday, appointment.getScheduledDate());
    assertEquals(BookingBucket.MORNING, appointment.getScheduledBucket());
    assertNull(appointment.getInternalNote());
  }

  public void testCancelRequiresReasonAndRemovesJobFromBoardAndAppointmentCounts() {
    var day = LocalDate.now(ZoneId.of(garage.getTimezone()));
    var job = job(JobStage.BOOKED, day);
    job.setId(42L);
    try {
      service.stage(GARAGE_ID, 42L, new JobStageDTO(JobStage.CANCELLED, " ", null, null), "staff", false);
      fail("Expected a cancellation reason");
    } catch (org.springframework.web.server.ResponseStatusException ex) {
      assertEquals(400, ex.getStatusCode().value());
      assertEquals(JobStage.BOOKED, job.getStage());
    }
    var result = service.stage(GARAGE_ID, 42L,
      new JobStageDTO(JobStage.CANCELLED, "No show", null, null), "staff", false);
    assertEquals(JobStage.CANCELLED, result.stage());
    assertEquals("No show", result.cancellationReason());
    assertTrue(service.board(GARAGE_ID, day, day).booked().isEmpty());
    assertEquals(0, service.dashboard(GARAGE_ID).todayBookingCount());
  }

  public void testRestoringCancelledOnFullDayRequiresAdminOverride() {
    garage.setMaxDailyCapacity(1);
    var appointment = job(JobStage.CANCELLED, LocalDate.of(2024, 1, 1));
    appointment.setId(42L);
    appointment.setScheduledBucket(BookingBucket.MORNING);
    var input = new JobStageDTO(JobStage.BOOKED, null, "Extra mechanic", true);
    try {
      service.stage(GARAGE_ID, 42L, input, "staff", false);
      fail("Expected capacity conflict");
    } catch (org.springframework.web.server.ResponseStatusException ex) {
      assertEquals(409, ex.getStatusCode().value());
      assertEquals(JobStage.CANCELLED, appointment.getStage());
    }
    service.stage(GARAGE_ID, 42L, input, "admin", true);
    assertEquals(JobStage.BOOKED, appointment.getStage());
    assertTrue(appointment.getInternalNote().contains("Extra mechanic"));
  }

  public void testStartingWorkKeepsAppointmentTotalAndMovesTheWorkQueue() {
    var appointment = job(JobStage.BOOKED, LocalDate.now(ZoneId.of(garage.getTimezone())));
    var before = service.dashboard(GARAGE_ID);
    assertEquals(1, before.todayBookingCount());
    assertEquals(1, before.todayExpectedArrivalCount());
    assertEquals(1, before.notCheckedInCount());
    assertEquals(0, before.inProgressCount());

    appointment.setStage(JobStage.IN_PROGRESS);
    var after = service.dashboard(GARAGE_ID);
    assertEquals(1, after.todayBookingCount());
    assertEquals(0, after.todayExpectedArrivalCount());
    assertEquals(0, after.notCheckedInCount());
    assertEquals(1, after.inProgressCount());
  }

  public void testRequestAndQuoteFollowUpCountsKeepTheirBusinessMeaning() {
    var future = Instant.now().plusSeconds(86400);
    var past = Instant.now().minusSeconds(86400);
    request(1, RequestType.BOOKING, RequestStatus.PENDING);
    request(2, RequestType.QUOTE, RequestStatus.PENDING);
    request(3, RequestType.QUOTE, RequestStatus.PENDING);
    quote(3, QuoteStatus.DRAFT, future);
    for (long id = 4; id <= 11; id++) request(id, RequestType.QUOTE, RequestStatus.AWAITING_CUSTOMER);
    quote(4, QuoteStatus.PUBLISHED, future);
    quote(5, QuoteStatus.PUBLISHED, past);
    quote(6, QuoteStatus.DECLINED, future);
    quote(7, QuoteStatus.CANCELLED, future);
    quote(8, QuoteStatus.ACCEPTED, future);
    quote(9, QuoteStatus.ACCEPTED, past); // Accepted prices survive link expiry.
    quote(10, QuoteStatus.ACCEPTED, future);
    job(JobStage.CANCELLED, null).setRequestId(10L); // Even a cancelled job means already converted.
    quote(11, QuoteStatus.PUBLISHED, future);
    job(JobStage.COLLECTED, null).setRequestId(11L);
    request(12, RequestType.BOOKING, RequestStatus.CLOSED);
    quote(12, QuoteStatus.PUBLISHED, future);
    request(13, RequestType.QUOTE, RequestStatus.CONVERTED);
    quote(13, QuoteStatus.ACCEPTED, future);

    assertEquals(new DashboardDTO(1, 2, 1, 2, 0, 0, 0, 0, 0, 0, 0), service.dashboard(GARAGE_ID));
  }

  public void testArrivalDatesUseGarageTimezone() {
    // These zones are 26 hours apart, so their local dates always differ.
    var westernZone = ZoneId.of("Etc/GMT+12");
    var easternZone = ZoneId.of("Pacific/Kiritimati");
    var now = Instant.now();
    var westernToday = now.atZone(westernZone).toLocalDate();
    var easternToday = now.atZone(easternZone).toLocalDate();
    assertTrue(westernToday.isBefore(easternToday));

    garage.setTimezone(westernZone.getId());
    job(JobStage.BOOKED, westernToday);
    job(JobStage.BOOKED, westernToday.plusDays(1));
    var western = service.dashboard(GARAGE_ID);
    assertEquals(1, western.todayExpectedArrivalCount());
    assertEquals(1, western.todayBookingCount());
    assertEquals(1, western.tomorrowBookingCount());
    assertEquals(1, western.notCheckedInCount());
    assertEquals(0, western.overdueArrivalCount());

    jobs.clear();
    garage.setTimezone(easternZone.getId());
    job(JobStage.BOOKED, westernToday);
    job(JobStage.BOOKED, easternToday);
    job(JobStage.BOOKED, easternToday.plusDays(1));
    var eastern = service.dashboard(GARAGE_ID);
    assertEquals(1, eastern.todayExpectedArrivalCount());
    assertEquals(1, eastern.todayBookingCount());
    assertEquals(1, eastern.tomorrowBookingCount());
    assertEquals(2, eastern.notCheckedInCount());
    assertEquals(1, eastern.overdueArrivalCount());
  }

  public void testDeletingMistakenBookingPreservesStageAndKey() {
    var booking = job(JobStage.BOOKED, LocalDate.now());
    booking.setId(42L);
    booking.setIdempotencyKey("book-42");
    service.deleteJobs(GARAGE_ID, List.of(42L));
    assertNotNull(booking.getDeletedAt());
    assertEquals(JobStage.BOOKED, booking.getStage());
    assertEquals("book-42", booking.getIdempotencyKey());
    assertTrue(timeline.isEmpty());
  }
}
