package com.tothemoon.util;

import com.tothemoon.enums.PricingType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;

/** VAT-inclusive prices in cents. Round each line before grouping by VAT rate. */
public final class PricingCalculator {
  private PricingCalculator() {}

  public record Input(Long unitPriceCents, int quantityHundredths, Integer vatRateBp, boolean cancelled) {}
  public record LineAmounts(Long grossCents, Long netCents, Long vatCents) {}
  public record VatBreakdown(int vatRateBp, long netCents, long vatCents, long grossCents) {}
  public record Summary(Long subtotalCents, Long vatTotalCents, Long totalCents, long pricedItemsTotalCents,
                        boolean priceIncomplete, List<VatBreakdown> vatBreakdown, List<LineAmounts> lines) {}

  public static Long cataloguePrice(PricingType type, Long defaultPriceCents) {
    return switch (type) {
      case FIXED -> defaultPriceCents;
      case FREE -> 0L;
      case FROM, QUOTE_REQUIRED -> null;
    };
  }

  public static long grossCents(long unitPriceCents, int quantityHundredths) {
    return BigDecimal.valueOf(unitPriceCents)
      .multiply(BigDecimal.valueOf(quantityHundredths))
      .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
      .longValueExact();
  }

  public static LineAmounts line(Long unitPriceCents, int quantityHundredths, Integer vatRateBp) {
    if (unitPriceCents == null) return new LineAmounts(null, null, null);
    long gross = grossCents(unitPriceCents, quantityHundredths);
    if (vatRateBp == null) return new LineAmounts(gross, null, null);
    long net = BigDecimal.valueOf(gross)
      .multiply(BigDecimal.valueOf(10000))
      .divide(BigDecimal.valueOf(10000L + vatRateBp), 0, RoundingMode.HALF_UP)
      .longValueExact();
    return new LineAmounts(gross, net, gross - net);
  }

  /** Keep response lines in input order, including cancelled lines, but exclude them from every total. */
  public static Summary calculate(List<Input> items) {
    var lines = new ArrayList<LineAmounts>(items.size());
    var groups = new TreeMap<Integer, VatBreakdown>(Comparator.reverseOrder());
    long priced = 0, net = 0, vat = 0;
    boolean incomplete = false;
    for (var item : items) {
      var amounts = line(item.unitPriceCents(), item.quantityHundredths(), item.vatRateBp());
      lines.add(amounts);
      if (item.cancelled()) continue;
      if (amounts.grossCents() != null) priced = Math.addExact(priced, amounts.grossCents());
      if (amounts.vatCents() == null) {
        incomplete = true;
        continue;
      }
      net = Math.addExact(net, amounts.netCents());
      vat = Math.addExact(vat, amounts.vatCents());
      int rate = item.vatRateBp();
      var group = groups.getOrDefault(rate, new VatBreakdown(rate, 0, 0, 0));
      groups.put(rate, new VatBreakdown(rate, Math.addExact(group.netCents(), amounts.netCents()),
        Math.addExact(group.vatCents(), amounts.vatCents()), Math.addExact(group.grossCents(), amounts.grossCents())));
    }
    boolean complete = !incomplete && !groups.isEmpty();
    return new Summary(complete ? net : null, complete ? vat : null, complete ? priced : null, priced,
      !complete, List.copyOf(groups.values()), List.copyOf(lines));
  }
}
