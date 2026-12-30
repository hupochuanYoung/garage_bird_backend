package com.tothemoon.dto.request;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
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
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long customerId,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long vehicleId,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long latestQuoteId,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long latestQuoteTotalCents,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String requestNumber,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String displayStatus,
  String customerNote,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String internalNote,
  @NotNull RequestType type,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) RequestStatus status,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) RequestSource source,
  ContactChannel contactChannel,
  @Valid ContactDTO customer,
  @Valid VehicleIdentityDTO vehicle,
  @Valid List<@NotNull RequestItemDTO> items,
  LocalDate preferredDate,
  BookingBucket preferredBucket,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) QuoteStatus latestQuoteStatus,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Instant latestQuoteValidUntil,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Instant createdAt,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) RequestClosedReason closedReason,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Boolean deleted,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) java.time.Instant deletedAt
) {
  public record RequestItemDTO(
    Long serviceId,
    String description,
    String note,
    @Positive Integer quantityHundredths,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) Integer defaultVatRateBp,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) Boolean deleted,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) java.time.Instant deletedAt,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) String serviceName,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) ServiceCategory serviceCategory,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) PricingType pricingType,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) Integer estimatedMinutes,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) ItemUnit unit
  ) {
  }
}
