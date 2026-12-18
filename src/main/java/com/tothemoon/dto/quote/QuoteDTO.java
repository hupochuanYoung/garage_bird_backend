package com.tothemoon.dto.quote;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.tothemoon.enums.ContactChannel;
import com.tothemoon.enums.ItemUnit;
import com.tothemoon.enums.QuoteStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record QuoteDTO(
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long requestId,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long subtotalCents,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long vatTotalCents,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long totalCents,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String quoteNumber,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String currency,
  String customerNote,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String decisionActor,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String decisionNote,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String cancellationReason,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String shareUrl,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Integer version,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) QuoteStatus status,
  @NotNull @Valid List<@NotNull QuoteItemDTO> items,
  Instant validUntil,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Instant publishedAt,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Instant acceptedAt,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Instant declinedAt,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) ContactChannel decisionChannel
) {
  /**
   * On input, id and lineTotalCents are ignored (totals are computed server-side).
   */
  public record QuoteItemDTO(
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
    Long serviceId,
    @NotNull @PositiveOrZero Long unitPriceCents,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long lineTotalCents,
    @NotNull String description,
    @NotNull @Positive Integer quantityHundredths,
    @NotNull @PositiveOrZero Integer vatRateBp,
    @NotNull ItemUnit unit
  ) {
  }
}
