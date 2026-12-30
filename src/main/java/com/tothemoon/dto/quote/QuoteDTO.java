package com.tothemoon.dto.quote;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tothemoon.dto.service.ServiceDTO.ServiceSnapshot;
import com.tothemoon.dto.common.*;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record QuoteDTO(
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
  QuoteType type,
  IntakeSource source,
  ContactChannel contactChannel,
  java.time.LocalDate preferredDate,
  BookingBucket preferredBucket,
  String internalNote,
  String quoteNote,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Instant closedAt,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) QuoteClosedReason closedReason,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) PricingDTO pricing,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String quoteNumber,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String currency,
  String customerNote,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String decisionActor,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String decisionNote,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String cancellationReason,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String shareUrl,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) QuoteStatus status,
  @NotNull @Valid List<@NotNull QuoteItemDTO> items,
  Instant validUntil,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Instant createdAt,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Instant publishedAt,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Instant firstPublishedAt,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Instant acceptedAt,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Instant declinedAt,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) ContactChannel decisionChannel,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Boolean deleted,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) java.time.Instant deletedAt,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Integer revision,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) GarageSnapshot garage,
  @Valid ContactDTO customer,
  @Valid VehicleIdentityDTO vehicle
) {
  /**
   * Only PUT may identify existing lines. Totals and catalog fields are server-managed.
   */
  public record QuoteItemDTO(
    @Positive Long id,
    @NotNull @Positive Long serviceId,
    @PositiveOrZero Long unitPriceCents,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long lineTotalCents,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long lineVatCents,
    @jakarta.validation.constraints.Size(max = 500) String description,
    @Positive Integer quantityHundredths,
    @PositiveOrZero Integer vatRateBp,
    ItemUnit unit,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) Boolean deleted,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) java.time.Instant deletedAt,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) ServiceSnapshot serviceSnapshot
  ) {
  }

  public record GarageSnapshot(String name, String phone, String email, String addressLine1,
                               String addressLine2, String city, String county, String eircode) {}
}
