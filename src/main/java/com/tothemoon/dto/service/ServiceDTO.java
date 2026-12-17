package com.tothemoon.dto.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tothemoon.enums.ItemUnit;
import com.tothemoon.enums.PricingType;
import com.tothemoon.enums.ServiceCategory;
import com.tothemoon.enums.ServiceOrigin;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ServiceDTO(
  Long id,
  Long defaultPriceCents,
  String name,
  String description,
  ServiceCategory category,
  ServiceOrigin origin,
  PricingType pricingType,
  ItemUnit unit,
  Integer defaultVatRateBp,
  Integer estimatedMinutes,
  Integer sortOrder,
  boolean active,
  boolean visibleOnline,
  boolean bookableOnline
) {
}
