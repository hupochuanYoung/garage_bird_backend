package com.tothemoon.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/**
 * One automatic-notification rule. Which fields apply depends on the rule: bookingReminder and
 * nctReminder use daysBefore + sendTime, serviceReminder uses daysAfterService + sendTime, and the
 * rest use only `enabled`. The service layer validates that per rule.
 */
public record NotificationRuleDTO(
    Boolean enabled,
    @Min(0) @Max(3650) Integer daysBefore,
    @Min(1) @Max(3650) Integer daysAfterService,
    LocalTime sendTime) {}
