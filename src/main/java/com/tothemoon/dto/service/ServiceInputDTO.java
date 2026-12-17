package com.tothemoon.dto.service;

import com.tothemoon.enums.ItemUnit;
import com.tothemoon.enums.PricingType;
import com.tothemoon.enums.ServiceCategory;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record ServiceInputDTO(
  @NotNull String name,
  String description,
  ServiceCategory category,
  @NotNull PricingType pricingType,
  @PositiveOrZero Long defaultPriceCents,
  ItemUnit unit,
  @PositiveOrZero Integer defaultVatRateBp,
  @PositiveOrZero Integer estimatedMinutes,
  Integer sortOrder,
  Boolean active,
  Boolean visibleOnline,
  Boolean bookableOnline
) {
}
