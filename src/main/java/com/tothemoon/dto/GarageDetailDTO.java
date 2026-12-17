package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record GarageDetailDTO(
    Long id,
    String name,
    String phone,
    String email,
    String addressLine1,
    String addressLine2,
    String city,
    String county,
    String eircode,
    String timezone,
    String currency,
    Integer maxDailyCapacity,
    Integer leadTimeHours,
    List<BusinessHoursDTO> businessHours,
    List<GarageClosureDTO> closures,
    NotificationSettingsDTO notificationSettings) {}
