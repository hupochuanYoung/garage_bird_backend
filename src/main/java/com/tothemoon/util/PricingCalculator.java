package com.tothemoon.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Spec section 7. All prices are VAT-inclusive cents; each line is rounded HALF_UP independently.
 * gross = round(unit * qtyHundredths / 100); net = round(gross * 10000 / (10000 + vatBp)); vat = gross - net.
 */
public final class PricingCalculator {

  private PricingCalculator() {}

  public record LineAmounts(long grossCents, long netCents, long vatCents) {}

  public static long grossCents(long unitPriceCents, int quantityHundredths) {
    return BigDecimal.valueOf(unitPriceCents)
        .multiply(BigDecimal.valueOf(quantityHundredths))
        .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
        .longValueExact();
  }

  public static LineAmounts line(long unitPriceCents, int quantityHundredths, int vatRateBp) {
    long gross = grossCents(unitPriceCents, quantityHundredths);
    long net =
        BigDecimal.valueOf(gross)
            .multiply(BigDecimal.valueOf(10000))
            .divide(BigDecimal.valueOf(10000L + vatRateBp), 0, RoundingMode.HALF_UP)
            .longValueExact();
    return new LineAmounts(gross, net, gross - net);
  }
}
