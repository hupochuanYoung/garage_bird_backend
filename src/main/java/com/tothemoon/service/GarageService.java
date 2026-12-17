package com.tothemoon.service;

import com.tothemoon.dto.garage.GarageClosureDTO;
import com.tothemoon.dto.garage.GarageClosureInputDTO;
import com.tothemoon.dto.garage.GarageDTO;
import com.tothemoon.dto.garage.GarageDTO.BusinessHoursDTO;
import com.tothemoon.dto.garage.GarageInputDTO;
import com.tothemoon.dto.portal.AvailabilityDTO;
import com.tothemoon.dto.portal.PublicGarageDTO;
import com.tothemoon.entity.*;
import com.tothemoon.enums.BookingBucket;
import com.tothemoon.enums.JobStage;
import com.tothemoon.mapper.GarageMapper;
import com.tothemoon.mapper.ServiceCatalogMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;

import static com.tothemoon.service.TenantData.*;

@Service
@Transactional
public class GarageService {
  private final TenantData d;
  private final GarageMapper gm;
  private final ServiceCatalogMapper sm;

  public GarageService(TenantData d, GarageMapper gm, ServiceCatalogMapper sm) {
    this.d = d;
    this.gm = gm;
    this.sm = sm;
  }

  private List<GarageBusinessHoursEntity> hours(long id) {
    return d.list(GarageBusinessHoursEntity.class, id, "", Map.of(), " order by e.dayOfWeek,e.openTime,e.id");
  }

  public GarageDTO settings(long g) {
    return gm.toDto(d.garage(g, false), hours(g));
  }

  public GarageEntity publicGarage(long g) {
    GarageEntity e = d.garage(g, false);
    if (!Boolean.TRUE.equals(e.getActive())) throw missing();
    return e;
  }

  public PublicGarageDTO profile(long g) {
    return gm.toPublic(publicGarage(g), hours(g), d.list(GarageServiceEntity.class, g, " and e.active=true and e.visibleOnline=true", Map.of(), " order by e.sortOrder,e.id").stream().map(sm::toPublicDto).toList());
  }

  private List<JobEntity> booked(long g) {
    return d.list(JobEntity.class, g, " and e.stage=:stage", Map.of("stage", JobStage.BOOKED), "");
  }

  public GarageDTO update(long g, GarageInputDTO in, Set<String> fields) {
    GarageEntity e = d.garage(g, true);
    if (fields.contains("name")) {
      require(in.name() != null && !in.name().isBlank(), "Name required");
      e.setName(in.name());
    }
    if (fields.contains("phone")) e.setPhone(in.phone());
    if (fields.contains("email")) e.setEmail(in.email());
    if (fields.contains("addressLine1")) e.setAddressLine1(in.addressLine1());
    if (fields.contains("addressLine2")) e.setAddressLine2(in.addressLine2());
    if (fields.contains("city")) e.setCity(in.city());
    if (fields.contains("county")) e.setCounty(in.county());
    if (fields.contains("eircode")) e.setEircode(in.eircode());
    if (fields.contains("latitude")) e.setLatitude(in.latitude());
    if (fields.contains("longitude")) e.setLongitude(in.longitude());
    require((e.getLatitude() == null) == (e.getLongitude() == null), "Coordinates must be paired");
    if (fields.contains("timezone")) {
      require(in.timezone() != null, "Timezone required");
      try {
        ZoneId.of(in.timezone());
      } catch (DateTimeException ex) {
        require(false, "Invalid timezone");
      }
      conflict(booked(g).isEmpty() || e.getTimezone().equals(in.timezone()), "Existing bookings");
      e.setTimezone(in.timezone());
    }
    if (fields.contains("currency")) {
      require(in.currency() != null && in.currency().matches("[A-Z]{3}"), "Currency required");
      conflict(d.list(JobEntity.class, g).isEmpty() && d.list(QuoteEntity.class, g).isEmpty() || e.getCurrency().equals(in.currency()), "Existing prices");
      e.setCurrency(in.currency());
    }
    if (fields.contains("maxDailyCapacity")) {
      require(in.maxDailyCapacity() != null && in.maxDailyCapacity() >= 0, "Invalid capacity");
      e.setMaxDailyCapacity(in.maxDailyCapacity());
    }
    if (fields.contains("leadTimeHours")) {
      require(in.leadTimeHours() != null && in.leadTimeHours() >= 0, "Invalid lead time");
      e.setLeadTimeHours(in.leadTimeHours());
    }
    if (fields.contains("active")) {
      require(in.active() != null, "Active required");
      e.setActive(in.active());
    }
    if (fields.contains("businessHours")) {
      require(in.businessHours() != null, "Business hours required");
      List<BusinessHoursDTO> rows = in.businessHours();
      for (var h : rows) {
        require(h.dayOfWeek() != null && h.dayOfWeek() >= 1 && h.dayOfWeek() <= 7 && h.openTime() != null && h.closeTime() != null && h.openTime().isBefore(h.closeTime()), "Invalid opening interval");
        require(rows.stream().filter(x -> x.dayOfWeek().equals(h.dayOfWeek()) && x.openTime().isBefore(h.closeTime()) && h.openTime().isBefore(x.closeTime())).count() == 1, "Overlapping hours");
      }
      hours(g).forEach(d::delete);
      for (var h : rows) {
        GarageBusinessHoursEntity x = new GarageBusinessHoursEntity();
        x.setGarageId(g);
        x.setDayOfWeek(h.dayOfWeek());
        x.setOpenTime(h.openTime());
        x.setCloseTime(h.closeTime());
        d.insert(x);
      }
    }
    for (var j : booked(g)) {
      var a = availability(e, j.getScheduledDate(), false, j.getId());
      conflict(a.availableBuckets().contains(j.getScheduledBucket()) && a.remainingCapacity() > 0, "Settings conflict with booked job");
    }
    return settings(g);
  }

  public List<GarageClosureDTO> closures(long g, LocalDate from, LocalDate to) {
    return d.list(GarageClosureEntity.class, g).stream().filter(c -> (from == null || !c.getEndDate().isBefore(from)) && (to == null || !c.getStartDate().isAfter(to))).map(gm::toClosureDto).toList();
  }

  public GarageClosureDTO closure(long g, GarageClosureInputDTO in) {
    d.garage(g, true);
    require(!in.startDate().isAfter(in.endDate()), "Invalid closure dates");
    conflict(booked(g).stream().noneMatch(j -> !j.getScheduledDate().isBefore(in.startDate()) && !j.getScheduledDate().isAfter(in.endDate())), "Existing bookings in closure");
    GarageClosureEntity c = new GarageClosureEntity();
    c.setGarageId(g);
    c.setStartDate(in.startDate());
    c.setEndDate(in.endDate());
    c.setReason(in.reason());
    return gm.toClosureDto(d.insert(c));
  }

  public void removeClosure(long g, long id) {
    d.garage(g, true);
    d.delete(d.find(GarageClosureEntity.class, g, id));
  }

  public List<AvailabilityDTO> availability(long g, LocalDate from, LocalDate to, boolean publicView) {
    GarageEntity e = publicView ? publicGarage(g) : d.garage(g, false);
    require(from != null && to != null && !from.isAfter(to) && java.time.temporal.ChronoUnit.DAYS.between(from, to) < 90, "Invalid range");
    return from.datesUntil(to.plusDays(1)).map(date -> availability(e, date, true, null)).toList();
  }

  public AvailabilityDTO availability(GarageEntity e, LocalDate date, boolean lead, Long excluding) {
    long g = e.getId();
    boolean closed = d.list(GarageClosureEntity.class, g, " and e.startDate<=:date and e.endDate>=:date", Map.of("date", date), "").size() > 0;
    List<BookingBucket> buckets = new ArrayList<>();
    ZonedDateTime threshold = ZonedDateTime.now(ZoneId.of(e.getTimezone())).plusHours(lead ? e.getLeadTimeHours() : 0);
    if (Boolean.TRUE.equals(e.getActive()) && !closed) {
      for (var bucket : List.of(BookingBucket.MORNING, BookingBucket.AFTERNOON)) {
        var start = bucket == BookingBucket.MORNING ? LocalTime.MIN : LocalTime.NOON;
        var end = bucket == BookingBucket.MORNING ? LocalTime.NOON : LocalTime.MAX;
        if (hours(g).stream().filter(h -> h.getDayOfWeek() == date.getDayOfWeek().getValue()).anyMatch(h -> {
          LocalTime a = h.getOpenTime().isAfter(start) ? h.getOpenTime() : start;
          LocalTime b = h.getCloseTime().isBefore(end) ? h.getCloseTime() : end;
          return a.isBefore(b) && (!lead || !date.atTime(a).atZone(threshold.getZone()).isBefore(threshold));
        })) buckets.add(bucket);
      }
      if (!buckets.isEmpty()) buckets.add(BookingBucket.ANYTIME);
      // ANYTIME can also use a remaining part of a currently open interval.
      if (lead && !buckets.contains(BookingBucket.ANYTIME) && hours(g).stream().filter(h -> h.getDayOfWeek() == date.getDayOfWeek().getValue()).anyMatch(h -> date.atTime(h.getCloseTime()).atZone(threshold.getZone()).isAfter(threshold)))
        buckets.add(BookingBucket.ANYTIME);
    }
    long used = d.list(JobEntity.class, g, " and e.scheduledDate=:date and e.stage not in :excluded", Map.of("date", date, "excluded", List.of(JobStage.CANCELLED, JobStage.NO_SHOW)), "").stream().filter(j -> !Objects.equals(j.getId(), excluding)).count();
    int remaining = Math.max(0, e.getMaxDailyCapacity() - (int) used);
    return new AvailabilityDTO(date, remaining > 0 && !buckets.isEmpty(), remaining, buckets);
  }

  public void checkBooking(GarageEntity g, LocalDate date, BookingBucket bucket, Long excluding, boolean over, String reason) {
    require(date != null && bucket != null, "Date and bucket required");
    var a = availability(g, date, true, excluding);
    conflict(a.availableBuckets().contains(bucket), "No available opening window");
    conflict(a.remainingCapacity() > 0 || over && reason != null && !reason.isBlank(), "No appointment capacity");
  }
}
