package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record DashboardDTO(
    long pendingBookingCount,
    long pendingQuoteCount,
    long awaitingBookingCount,
    long todayBookings,
    long tomorrowBookings,
    long onHoldCount,
    long readyCount,
    long failedNotificationCount) {}
