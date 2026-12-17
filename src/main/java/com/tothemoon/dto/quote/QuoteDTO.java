package com.tothemoon.dto.quote;

import com.fasterxml.jackson.annotation.JsonInclude;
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
  Long id,
  Long requestId,
  Long subtotalCents,
  Long vatTotalCents,
  Long totalCents,
  String quoteNumber,
  String currency,
  String customerNote,
  String decisionActor,
  String decisionNote,
  String cancellationReason,
  String shareUrl,
  Integer version,
  QuoteStatus status,
  @NotNull @Valid List<QuoteItemDTO> items,
  Instant validUntil,
  Instant publishedAt,
  Instant acceptedAt,
  Instant declinedAt,
  ContactChannel decisionChannel
) {
  /**
   * On input, id and lineTotalCents are ignored (totals are computed server-side).
   */
  public record QuoteItemDTO(
    Long id,
    Long serviceId,
    @NotNull @PositiveOrZero Long unitPriceCents,
    Long lineTotalCents,
    @NotNull String description,
    @NotNull @Positive Integer quantityHundredths,
    @NotNull @PositiveOrZero Integer vatRateBp,
    @NotNull ItemUnit unit
  ) {
  }
}
