package com.tothemoon.dto.portal;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tothemoon.dto.garage.GarageSettingsDTO.BusinessHours;
import com.tothemoon.enums.ItemUnit;
import com.tothemoon.enums.PricingType;
import jakarta.validation.Valid;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PublicGarageDTO(
  String name,
  String phone,
  String addressLine1,
  String addressLine2,
  String city,
  String county,
  String eircode,
  String timezone,
  String currency,
  @Valid List<BusinessHours> businessHours,
  @Valid List<PublicServiceDTO> services
) {
  public record PublicServiceDTO(
    Long id,
    Long defaultPriceCents,
    String name,
    String description,
    PricingType pricingType,
    ItemUnit unit,
    boolean bookableOnline
  ) {
  }
}
