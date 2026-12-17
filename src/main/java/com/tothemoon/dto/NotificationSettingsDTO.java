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

public record NotificationSettingsDTO(
    Integer schemaVersion,
    @Valid NotificationRuleDTO bookingConfirmation,
    @Valid NotificationRuleDTO bookingReminder,
    @Valid NotificationRuleDTO bookingRescheduled,
    @Valid NotificationRuleDTO bookingCancelled,
    @Valid NotificationRuleDTO readyForCollection,
    @Valid NotificationRuleDTO nctReminder,
    @Valid NotificationRuleDTO serviceReminder) {}
