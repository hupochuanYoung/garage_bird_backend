package com.tothemoon.mapper;

import com.tothemoon.dto.portal.PublicGarageDTO.PublicServiceDTO;
import com.tothemoon.dto.service.ServiceDTO;
import com.tothemoon.entity.GarageServiceEntity;
import com.tothemoon.enums.PricingType;
import com.tothemoon.enums.ServiceOrigin;
import com.tothemoon.util.TextUtils;
import org.springframework.stereotype.Component;

@Component
public class ServiceCatalogMapper {
  public ServiceDTO toDto(GarageServiceEntity s) {
    return new ServiceDTO(s.getId(), s.getDefaultPriceCents(), s.getName(), s.getDescription(), s.getCategory(), s.getOrigin(), s.getPricingType(), s.getUnit(), s.getDefaultVatRateBp(), s.getEstimatedMinutes(), s.getSortOrder(), s.getActive(), s.getVisibleOnline(), s.getBookableOnline(), s.getDeletedAt() != null, s.getDeletedAt());
  }

  public PublicServiceDTO toPublicDto(GarageServiceEntity s) {
    return new PublicServiceDTO(s.getId(), s.getDefaultPriceCents(), s.getName(), s.getDescription(), s.getPricingType(), s.getUnit(), s.getBookableOnline());
  }

  /**
   * New services are always GARAGE_CUSTOM; origin is system controlled, never client input.
   */
  public GarageServiceEntity fromUpsert(Long garageId, ServiceDTO in) {
    GarageServiceEntity garageService = new GarageServiceEntity();
    garageService.setGarageId(garageId);
    garageService.setOrigin(ServiceOrigin.GARAGE_CUSTOM);
    applyUpsert(garageService, in);
    return garageService;
  }

  public void applyUpsert(GarageServiceEntity s, ServiceDTO in) {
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
