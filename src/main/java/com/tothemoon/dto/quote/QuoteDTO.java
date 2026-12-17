package com.tothemoon.dto.quote;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tothemoon.enums.ContactChannel;
import com.tothemoon.enums.ItemUnit;
import com.tothemoon.enums.QuoteStatus;
import jakarta.validation.Valid;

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
  @Valid List<QuoteItemDTO> items,
  Instant validUntil,
  Instant publishedAt,
  Instant acceptedAt,
  Instant declinedAt,
  ContactChannel decisionChannel
) {
  public record QuoteItemDTO(
    Long id,
    Long serviceId,
    Long unitPriceCents,
    Long lineTotalCents,
    String description,
    Integer quantityHundredths,
    Integer vatRateBp,
    ItemUnit unit
  ) {
  }
}
