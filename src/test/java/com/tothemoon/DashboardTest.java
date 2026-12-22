package com.tothemoon;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tothemoon.dto.dashboard.DashboardDTO;
import com.tothemoon.entity.GarageEntity;
import com.tothemoon.entity.JobEntity;
import com.tothemoon.entity.JobItemEntity;
import com.tothemoon.dto.job.JobDTO.JobItemDTO;
import com.tothemoon.enums.JobItemType;
import com.tothemoon.enums.JobItemOperation;
import com.tothemoon.enums.ItemUnit;
import com.tothemoon.entity.QuoteEntity;
import com.tothemoon.entity.RequestEntity;
import com.tothemoon.enums.JobStage;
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
  private JobService service;

  @Override
  protected void setUp() {
    garage.setId(GARAGE_ID);
    garage.setTimezone("Europe/Dublin");
    service = new JobService(repository(GarageRepository.class), repository(JobRepository.class),
      repository(JobItemRepository.class), repository(JobStatusChangeRepository.class), null, null, null, repository(RequestRepository.class), null,
      repository(QuoteRepository.class), null, null, null, new JobMapper(new SnapshotMapper()), null, null, null);
  }

  private <T> T repository(Class<T> type) {
    return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
      (proxy, method, args) -> {
        if (type == JobItemRepository.class && method.getName().equals("saveAndFlush")) {
          var line = (JobItemEntity) args[0];
          assertEquals(Long.valueOf(GARAGE_ID), line.getGarageId());
          lines.add(line);
          return line;
        }
        if (type == JobStatusChangeRepository.class && method.getName().equals("saveAndFlush")) return args[0];
        assertEquals("Every dashboard read must be scoped to the requested garage", GARAGE_ID, ((Long) args[0]).longValue());
        if (type == JobStatusChangeRepository.class) return List.of();
        if (method.getName().equals("countCapacityUsed")) return 1L;
        if (method.getName().equals("lockOrThrow")) return garage;
        if (type == JobRepository.class && method.getName().equals("getOrThrow"))
          return jobs.stream().filter(j -> args[1].equals(j.getId())).findFirst().orElseThrow();
        if (method.getName().equals("findByGarageIdAndScheduledDateAndStageInOrderByIdDesc")) {
          var stages = (java.util.Collection<?>) args[2];
          return jobs.stream().filter(j -> args[1].equals(j.getScheduledDate()) && stages.contains(j.getStage())).toList();
        }
        if (method.getName().equals("boardCounts")) return List.of();
        if (type == JobItemRepository.class) return lines;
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
    assertEquals(103, board.booked().size());
    assertEquals(JobStage.CHECKED_IN, board.booked().get(102).stage());
    assertEquals(2, board.inProgress().size());
    assertEquals(JobStage.ON_HOLD, board.inProgress().get(1).stage());
    assertEquals(1, board.ready().size());
    assertEquals(1, board.collected().size());
    assertTrue(service.board(GARAGE_ID, day.minusDays(1), day).booked().isEmpty());
  }

  public void testHourlyLabourUsesGarageRateAndExplicitQuantity() {
    garage.setLabourRateCents(6000L);
    var repair = job(JobStage.IN_PROGRESS, LocalDate.now());
    repair.setId(42L);
    repair.setEstimatedMinutes(240);
    var labour = new JobItemDTO(null, null, null, null, null, "Labour", null, JobItemType.LABOUR,
      150, 1350, ItemUnit.HOUR, null, JobItemOperation.ADD);
    var saved = service.updateItems(GARAGE_ID, 42L, List.of(labour));
    assertEquals(Long.valueOf(9000), saved.pricing().totalCents());
    garage.setLabourRateCents(7500L);
    var updated = service.updateItems(GARAGE_ID, 42L, List.of(labour));
    assertEquals(Long.valueOf(6000), updated.items().get(0).unitPriceCents());
    assertEquals(Long.valueOf(7500), updated.items().get(1).unitPriceCents());
    assertEquals(Long.valueOf(20250), updated.pricing().totalCents());
  }

  public void testEmptyGarageReturnsZeroCounts() {
    assertEquals(new DashboardDTO(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0), service.dashboard(GARAGE_ID));
  }

  public void testArrivalsAndWorkshopStagesAreSeparate() {
    var today = LocalDate.now(ZoneId.of(garage.getTimezone()));
    job(JobStage.BOOKED, today);
    job(JobStage.BOOKED, today);
    job(JobStage.BOOKED, today.plusDays(1));
    job(JobStage.BOOKED, today.minusDays(1));
    job(JobStage.BOOKED, today.minusDays(5));
    job(JobStage.BOOKED, today.plusDays(2));
    job(JobStage.CHECKED_IN, today);
    job(JobStage.CHECKED_IN, null); // Direct arrivals have no appointment date.
    job(JobStage.IN_PROGRESS, today.minusDays(1));
    job(JobStage.ON_HOLD, today.plusDays(1));
    job(JobStage.READY, today);
    for (var stage : List.of(JobStage.COLLECTED, JobStage.CANCELLED, JobStage.NO_SHOW)) {
      job(stage, today.minusDays(1));
      job(stage, today);
      job(stage, today.plusDays(1));
    }

    var dashboard = service.dashboard(GARAGE_ID);
    assertEquals(new DashboardDTO(0, 0, 0, 0, 5, 3, 4, 2, 2, 2, 1, 1, 1), dashboard);
    assertEquals(dashboard.todayExpectedArrivalCount() + dashboard.overdueArrivalCount(), dashboard.notCheckedInCount());
    var json = new ObjectMapper().valueToTree(dashboard);
    assertEquals(5, json.path("todayBookingCount").asInt());
    assertEquals(3, json.path("tomorrowBookingCount").asInt());
    assertEquals(4, json.path("notCheckedInCount").asInt());
    assertEquals(2, json.path("todayExpectedArrivalCount").asInt());
    assertEquals(2, json.path("overdueArrivalCount").asInt());
    assertEquals(2, json.path("checkedInCount").asInt());
    assertFalse(json.has("tomorrowExpectedArrivalCount"));
  }

  public void testBoardMoveBackToBookedKeepsExpiredSlotWithoutRebooking() {
    var yesterday = LocalDate.now(ZoneId.of(garage.getTimezone())).minusDays(1);
    var appointment = job(JobStage.IN_PROGRESS, yesterday);
    appointment.setId(42L);
    appointment.setScheduledBucket(BookingBucket.MORNING);
    var input = new JobStageDTO(JobStage.BOOKED, null, null, "Board move", null, null, true);
    service.stage(GARAGE_ID, 42L, input, "staff", false);
    assertEquals(JobStage.BOOKED, appointment.getStage());
    assertEquals(yesterday, appointment.getScheduledDate());
    assertEquals(BookingBucket.MORNING, appointment.getScheduledBucket());
    assertNull(appointment.getInternalNote());
  }

  public void testRestoringNoShowOnFullDayRequiresAdminOverride() {
    garage.setMaxDailyCapacity(1);
    var appointment = job(JobStage.NO_SHOW, LocalDate.of(2024, 1, 1));
    appointment.setId(42L);
    appointment.setScheduledBucket(BookingBucket.MORNING);
    var input = new JobStageDTO(JobStage.BOOKED, null, null, "Extra mechanic", null, null, true);
    try {
      service.stage(GARAGE_ID, 42L, input, "staff", false);
      fail("Expected capacity conflict");
    } catch (org.springframework.web.server.ResponseStatusException ex) {
      assertEquals(409, ex.getStatusCode().value());
      assertEquals(JobStage.NO_SHOW, appointment.getStage());
    }
    service.stage(GARAGE_ID, 42L, input, "admin", true);
    assertEquals(JobStage.BOOKED, appointment.getStage());
    assertTrue(appointment.getInternalNote().contains("Extra mechanic"));
  }

  public void testCheckingInKeepsAppointmentTotalAndMovesTheWorkQueue() {
    var appointment = job(JobStage.BOOKED, LocalDate.now(ZoneId.of(garage.getTimezone())));
    var before = service.dashboard(GARAGE_ID);
    assertEquals(1, before.todayBookingCount());
    assertEquals(1, before.todayExpectedArrivalCount());
    assertEquals(1, before.notCheckedInCount());
    assertEquals(0, before.checkedInCount());

    appointment.setStage(JobStage.CHECKED_IN);
    var after = service.dashboard(GARAGE_ID);
    assertEquals(1, after.todayBookingCount());
    assertEquals(0, after.todayExpectedArrivalCount());
    assertEquals(0, after.notCheckedInCount());
    assertEquals(1, after.checkedInCount());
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

    assertEquals(new DashboardDTO(1, 2, 1, 2, 0, 0, 0, 0, 0, 0, 0, 0, 0), service.dashboard(GARAGE_ID));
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
}
