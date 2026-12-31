package com.tothemoon.dto.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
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
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
  @PositiveOrZero Long defaultPriceCents,
  @NotNull String name,
  String description,
  ServiceCategory category,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) ServiceOrigin origin,
  @NotNull PricingType pricingType,
  ItemUnit unit,
  @PositiveOrZero Integer defaultVatRateBp,
  @PositiveOrZero Integer estimatedMinutes,
  Integer sortOrder,
  Boolean active,
  Boolean visibleOnline,
  Boolean bookableOnline,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Boolean deleted,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) java.time.Instant deletedAt
) {
  /** Read-only catalog data captured when the line was created. */
  public record ServiceSnapshot(int schemaVersion, java.time.Instant snapshotAt, String name,
      ServiceCategory category, PricingType pricingType, Integer estimatedMinutes,
      Long id, String description, ServiceOrigin origin, Long defaultPriceCents, Integer defaultVatRateBp,
      ItemUnit unit, Integer sortOrder, Boolean active, Boolean visibleOnline, Boolean bookableOnline) {}
}
