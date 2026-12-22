package com.tothemoon.dto.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PricingDTO(
  Long subtotalCents,
  Long vatTotalCents,
  Long totalCents,
  Long pricedItemsTotalCents,
  boolean priceIncomplete,
  List<VatBreakdownDTO> vatBreakdown
) {
  public record VatBreakdownDTO(int vatRateBp, long netCents, long vatCents, long grossCents) {}
}
