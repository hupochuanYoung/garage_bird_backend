package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record UpdateGarageSettingsDTO(
    @Min(0) Integer maxDailyCapacity,
    @Min(0) Integer leadTimeHours,
    @Valid List<BusinessHoursDTO> businessHours,
    @Valid NotificationSettingsDTO notificationSettings) {}
