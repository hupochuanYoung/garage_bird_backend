package com.tothemoon.dto.request;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tothemoon.dto.common.ContactDTO;
import com.tothemoon.dto.common.VehicleIdentityDTO;
import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record RequestDTO(
  Long id,
  Long customerId,
  Long vehicleId,
  Long latestQuoteId,
  Long latestQuoteTotalCents,
  String requestNumber,
  String displayStatus,
  String customerNote,
  String internalNote,
  @NotNull RequestType type,
  RequestStatus status,
  RequestSource source,
  ContactChannel contactChannel,
  @Valid ContactDTO customer,
  @Valid VehicleIdentityDTO vehicle,
  @Valid List<RequestItemDTO> items,
  LocalDate preferredDate,
  BookingBucket preferredBucket,
  QuoteStatus latestQuoteStatus,
  Instant createdAt,
  RequestClosedReason closedReason
) {
  public record RequestItemDTO(
    Long serviceId,
    String description,
    String note,
    @Positive Integer quantityHundredths
  ) {
  }
}
