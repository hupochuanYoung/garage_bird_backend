package com.tothemoon.mapper;

import com.tothemoon.dto.common.PricingDTO;
import com.tothemoon.dto.common.PricingDTO.VatBreakdownDTO;
import com.tothemoon.entity.QuoteEntity;
import com.tothemoon.util.PricingCalculator.Summary;
import java.util.List;

final class PricingMapper {
  private PricingMapper() {}

  static PricingDTO job(Summary summary, boolean detail) {
    return new PricingDTO(summary.subtotalCents(), summary.vatTotalCents(), summary.totalCents(),
      summary.pricedItemsTotalCents(), summary.priceIncomplete(), detail ? breakdown(summary) : null);
  }

  // Persisted quote totals are authoritative, including for list responses without lines.
  static PricingDTO quote(QuoteEntity quote, Summary detail) {
    return new PricingDTO(quote.getSubtotalCents(), quote.getVatTotalCents(), quote.getTotalCents(),
      quote.getTotalCents(), false, detail == null ? null : breakdown(detail));
  }

  private static List<VatBreakdownDTO> breakdown(Summary summary) {
    return summary.vatBreakdown().stream()
      .map(v -> new VatBreakdownDTO(v.vatRateBp(), v.netCents(), v.vatCents(), v.grossCents())).toList();
  }
}
