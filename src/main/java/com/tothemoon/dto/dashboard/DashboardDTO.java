package com.tothemoon.dto.dashboard;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record DashboardDTO(
  int pendingBookingCount,
  int pendingQuoteCount,
  int awaitingCustomerCount,
  int awaitingBookingCount,
  int todayBookingCount,
  int tomorrowBookingCount,
  int notCheckedInCount,
  int inProgressCount,
  int onHoldCount,
  int readyCount
) {
}
