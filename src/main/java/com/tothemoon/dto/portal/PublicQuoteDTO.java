package com.tothemoon.dto.portal;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tothemoon.dto.common.PricingDTO;
import com.tothemoon.enums.ItemUnit;
import com.tothemoon.enums.QuoteStatus;
import jakarta.validation.Valid;

import java.time.Instant;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PublicQuoteDTO(
  String quoteNumber,
  String vehicleDisplay,
  String currency,
  String customerNote,
  String quoteNote,
  QuoteStatus status,
  @Valid List<PublicQuoteItemDTO> items,
  PricingDTO pricing,
  Instant validUntil,
  Integer revision,
  com.tothemoon.dto.quote.QuoteDTO.GarageSnapshot garage
) {
  public record PublicQuoteItemDTO(
    String description,
    Integer quantityHundredths,
    ItemUnit unit,
    Long unitPriceCents,
    Long lineTotalCents,
    Integer vatRateBp,
    Long lineVatCents
  ) {
  }
}
