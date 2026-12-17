package com.tothemoon.dto.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tothemoon.enums.ItemUnit;
import com.tothemoon.enums.PricingType;
import com.tothemoon.enums.ServiceCategory;
import com.tothemoon.enums.ServiceOrigin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Used as both response and create/update request body.
 * On input, id and origin are ignored (origin is system controlled); null flags keep current/default values.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ServiceDTO(
  Long id,
  @PositiveOrZero Long defaultPriceCents,
  @NotNull String name,
  String description,
  ServiceCategory category,
  ServiceOrigin origin,
  @NotNull PricingType pricingType,
  ItemUnit unit,
  @PositiveOrZero Integer defaultVatRateBp,
  @PositiveOrZero Integer estimatedMinutes,
  Integer sortOrder,
  Boolean active,
  Boolean visibleOnline,
  Boolean bookableOnline
) {
}
