package com.tothemoon.service;

import com.tothemoon.dto.garage.GarageSettingsDTO;
import com.tothemoon.dto.garage.GarageSettingsDTO.BusinessHours;
import com.tothemoon.dto.portal.AvailabilityDTO;
import com.tothemoon.dto.portal.PublicGarageDTO;
import com.tothemoon.entity.*;
import com.tothemoon.enums.BookingBucket;
import com.tothemoon.enums.JobStage;
import com.tothemoon.mapper.GarageMapper;
import com.tothemoon.mapper.ServiceCatalogMapper;
import com.tothemoon.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;

import static com.tothemoon.util.Preconditions.*;

@Service
@Transactional
public class GarageService {
  private final GarageRepository garages;
  private final GarageBusinessHoursRepository hoursRepo;
  private final GarageClosureRepository closureRepo;
  private final GarageServiceRepository catalog;
  private final JobRepository jobRepo;
  private final QuoteRepository quoteRepo;
  private final GarageMapper gm;
  private final ServiceCatalogMapper sm;

  public GarageService(GarageRepository garages, GarageBusinessHoursRepository hoursRepo, GarageClosureRepository closureRepo, GarageServiceRepository catalog, JobRepository jobRepo, QuoteRepository quoteRepo, GarageMapper gm, ServiceCatalogMapper sm) {
    this.garages = garages;
    this.hoursRepo = hoursRepo;
    this.closureRepo = closureRepo;
    this.catalog = catalog;
    this.jobRepo = jobRepo;
    this.quoteRepo = quoteRepo;
    this.gm = gm;
    this.sm = sm;
  }

  private List<GarageBusinessHoursEntity> hours(long id) {
    return hoursRepo.findByGarageIdOrderByDayOfWeekAscOpenTimeAscIdAsc(id);
  }

  public GarageSettingsDTO settings(long g) {
    return gm.toDto(garages.getOrThrow(g), hours(g), closureRepo.findByGarageIdOrderByStartDateAscEndDateAscIdAsc(g));
  }

  public GarageEntity publicGarage(long g) {
    GarageEntity garage = garages.getOrThrow(g);
    if (!Boolean.TRUE.equals(garage.getActive())) throw missing();
    return garage;
  }

  public PublicGarageDTO profile(long g) {
    return gm.toPublic(publicGarage(g), hours(g), catalog.findByGarageIdAndActiveTrueAndVisibleOnlineTrueOrderBySortOrderAscIdAsc(g).stream()
        .filter(service -> service.getDefaultVatRateBp() != null && (service.getDefaultPriceCents() != null
            || service.getPricingType() == com.tothemoon.enums.PricingType.FREE))
        .map(sm::toPublicDto).toList());
  }

  private List<JobEntity> booked(long g) {
    return jobRepo.findByGarageIdAndStage(g, JobStage.BOOKED);
  }

  public GarageSettingsDTO update(long g, GarageSettingsDTO settings) {
    GarageEntity garage = garages.lockOrThrow(g);
    boolean capacityReduced = settings.maxDailyCapacity() != null && settings.maxDailyCapacity() < garage.getMaxDailyCapacity();
    if (settings.name() != null) {
      require(!settings.name().isBlank(), "Name required");
      garage.setName(settings.name());
    }
    if (settings.phone() != null) garage.setPhone(com.tothemoon.util.TextUtils.trimToNull(settings.phone()));
    if (settings.email() != null) garage.setEmail(com.tothemoon.util.TextUtils.trimToNull(settings.email()));
    if (settings.addressLine1() != null) garage.setAddressLine1(com.tothemoon.util.TextUtils.trimToNull(settings.addressLine1()));
    if (settings.addressLine2() != null) garage.setAddressLine2(com.tothemoon.util.TextUtils.trimToNull(settings.addressLine2()));
    if (settings.city() != null) garage.setCity(com.tothemoon.util.TextUtils.trimToNull(settings.city()));
    if (settings.county() != null) garage.setCounty(com.tothemoon.util.TextUtils.trimToNull(settings.county()));
    if (settings.eircode() != null) garage.setEircode(com.tothemoon.util.TextUtils.trimToNull(settings.eircode()));
    if (settings.latitude() != null) garage.setLatitude(settings.latitude());
    if (settings.longitude() != null) garage.setLongitude(settings.longitude());
    require((garage.getLatitude() == null) == (garage.getLongitude() == null), "Coordinates must be paired");
    if (settings.timezone() != null) {
      try {
        ZoneId.of(settings.timezone());
      } catch (DateTimeException ex) {
        require(false, "Invalid timezone");
      }
      conflict(booked(g).isEmpty() || garage.getTimezone().equals(settings.timezone()), "Existing bookings");
      garage.setTimezone(settings.timezone());
    }
    if (settings.currency() != null) {
      require(settings.currency().matches("[A-Z]{3}"), "Currency required");
      conflict(!jobRepo.existsByGarageId(g) && !quoteRepo.existsByGarageId(g) || garage.getCurrency().equals(settings.currency()), "Existing prices");
      garage.setCurrency(settings.currency());
    }
    if (settings.labourRateCents() != null) {
      require(settings.labourRateCents() >= 0, "Invalid labour rate");
      garage.setLabourRateCents(settings.labourRateCents());
    }
    if (settings.maxDailyCapacity() != null) {
      require(settings.maxDailyCapacity() >= 0, "Invalid capacity");
      garage.setMaxDailyCapacity(settings.maxDailyCapacity());
    }
    if (settings.leadTimeHours() != null) {
      require(settings.leadTimeHours() >= 0, "Invalid lead time");
      garage.setLeadTimeHours(settings.leadTimeHours());
    }
    if (settings.active() != null) {
      garage.setActive(settings.active());
    }
    if (settings.businessHours() != null) {
      List<BusinessHours> rows = settings.businessHours();
      for (var h : rows) {
        require(h.dayOfWeek() != null && h.dayOfWeek() >= 1 && h.dayOfWeek() <= 7 && h.openTime() != null && h.closeTime() != null && h.openTime().isBefore(h.closeTime()), "Invalid opening interval");
      }
      for (var h : rows) {
        require(rows.stream().filter(x -> x.dayOfWeek().equals(h.dayOfWeek()) && x.openTime().isBefore(h.closeTime()) && h.openTime().isBefore(x.closeTime())).count() == 1, "Overlapping hours");
      }
      hoursRepo.deleteAllAndFlush(hours(g));
      for (var h : rows) {
        GarageBusinessHoursEntity garageBusinessHours = new GarageBusinessHoursEntity();
        garageBusinessHours.setGarageId(g);
        garageBusinessHours.setDayOfWeek(h.dayOfWeek());
        garageBusinessHours.setOpenTime(h.openTime());
        garageBusinessHours.setCloseTime(h.closeTime());
        hoursRepo.save(garageBusinessHours);
      }
    }
    if (settings.closures() != null) {
      closureRepo.deleteAllAndFlush(closureRepo.findAllByGarageIdOrderByIdAsc(g));
      for (var row : settings.closures()) {
        require(row.startDate() != null && row.endDate() != null && !row.startDate().isAfter(row.endDate()), "Invalid closure dates");
        var closure = new GarageClosureEntity();
        closure.setGarageId(g);
        closure.setStartDate(row.startDate());
        closure.setEndDate(row.endDate());
        closure.setReason(row.reason());
        closureRepo.save(closure);
      }
      closureRepo.flush();
    }
    for (var j : booked(g)) {
      var a = availability(garage, j.getScheduledDate(), false, j.getId());
      conflict(a.availableBuckets().contains(j.getScheduledBucket()) && (!capacityReduced || a.remainingCapacity() > 0), "Settings conflict with booked job");
    }
    return settings(g);
  }

  public List<AvailabilityDTO> availability(long g, LocalDate from, LocalDate to, boolean publicView) {
    GarageEntity garage = publicView ? publicGarage(g) : garages.getOrThrow(g);
    require(from != null && to != null && !from.isAfter(to) && java.time.temporal.ChronoUnit.DAYS.between(from, to) < 90, "Invalid range");
    return from.datesUntil(to.plusDays(1)).map(date -> availability(garage, date, true, null)).toList();
  }

  public AvailabilityDTO availability(GarageEntity garage, LocalDate date, boolean lead, Long excluding) {
    long g = garage.getId();
    boolean closed = closureRepo.existsByGarageIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(g, date, date);
    List<BookingBucket> buckets = new ArrayList<>();
    ZonedDateTime threshold = ZonedDateTime.now(ZoneId.of(garage.getTimezone())).plusHours(lead ? garage.getLeadTimeHours() : 0);
    if (Boolean.TRUE.equals(garage.getActive()) && !closed) {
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
    List<JobStage> freeing = List.of(JobStage.CANCELLED);
    long used = excluding == null ? jobRepo.countCapacityUsed(g, date, freeing) : jobRepo.countCapacityUsedExcluding(g, date, freeing, excluding);
    int remaining = Math.max(0, garage.getMaxDailyCapacity() - (int) used);
    return new AvailabilityDTO(date, remaining > 0 && !buckets.isEmpty(), remaining, buckets);
  }

  public void checkBooking(GarageEntity g, LocalDate date, BookingBucket bucket, Long excluding, boolean over, String reason) {
    require(date != null && bucket != null, "Date and bucket required");
    var a = availability(g, date, true, excluding);
    conflict(a.availableBuckets().contains(bucket), "No available opening window");
    conflict(a.remainingCapacity() > 0 || over && reason != null && !reason.isBlank(), "No appointment capacity");
  }
}
