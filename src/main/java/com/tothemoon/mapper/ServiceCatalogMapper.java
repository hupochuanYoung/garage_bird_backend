package com.tothemoon.mapper;

import com.tothemoon.dto.GarageServiceDTO;
import com.tothemoon.dto.PublicServiceDTO;
import com.tothemoon.dto.UpsertGarageServiceDTO;
import com.tothemoon.entity.GarageServiceEntity;
import com.tothemoon.enums.*;
import com.tothemoon.util.TextUtils;
import org.springframework.stereotype.Component;

@Component
public class ServiceCatalogMapper {

  public GarageServiceDTO toDto(GarageServiceEntity s) {
    return new GarageServiceDTO(
        s.getId(),
        s.getName(),
        s.getDescription(),
        s.getCategory(),
        s.getPricingType(),
        s.getDefaultPriceCents(),
        s.getUnit(),
        s.getEstimatedMinutes(),
        s.getOrigin(),
        s.getActive(),
        s.getVisibleOnline(),
        s.getBookableOnline());
  }

  public PublicServiceDTO toPublicDto(GarageServiceEntity s) {
    return new PublicServiceDTO(
        s.getId(),
        s.getName(),
        s.getDescription(),
        s.getPricingType(),
        s.getDefaultPriceCents(),
        s.getUnit(),
        s.getBookableOnline());
  }

  /** New services are always GARAGE_CUSTOM; origin is system controlled, never client input. */
  public GarageServiceEntity fromUpsert(Long garageId, UpsertGarageServiceDTO in) {
    GarageServiceEntity s = new GarageServiceEntity();
    s.setGarageId(garageId);
    s.setOrigin(ServiceOrigin.GARAGE_CUSTOM);
    applyUpsert(s, in);
    return s;
  }

  public void applyUpsert(GarageServiceEntity s, UpsertGarageServiceDTO in) {
    s.setName(TextUtils.trimToNull(in.name()));
    s.setDescription(TextUtils.trimToNull(in.description()));
    if (in.category() != null) s.setCategory(in.category());
    s.setPricingType(in.pricingType());
    s.setDefaultPriceCents(in.pricingType() == PricingType.FREE ? Long.valueOf(0) : in.defaultPriceCents());
    s.setDefaultVatRateBp(in.defaultVatRateBp());
    if (in.unit() != null) s.setUnit(in.unit());
    s.setEstimatedMinutes(in.estimatedMinutes());
    if (in.active() != null) s.setActive(in.active());
    if (in.visibleOnline() != null) s.setVisibleOnline(in.visibleOnline());
    if (in.bookableOnline() != null) s.setBookableOnline(in.bookableOnline());
    if (in.sortOrder() != null) s.setSortOrder(in.sortOrder());
  }
}
