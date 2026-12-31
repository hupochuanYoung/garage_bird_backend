package com.tothemoon.mapper;

import com.tothemoon.dto.garage.GarageSettingsDTO;
import com.tothemoon.dto.garage.GarageSettingsDTO.BusinessHours;
import com.tothemoon.dto.garage.GarageSettingsDTO.Closure;
import com.tothemoon.dto.portal.PublicGarageDTO;
import com.tothemoon.dto.portal.PublicGarageDTO.PublicServiceDTO;
import com.tothemoon.entity.GarageBusinessHoursEntity;
import com.tothemoon.entity.GarageClosureEntity;
import com.tothemoon.entity.GarageEntity;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class GarageMapper {
  public BusinessHours toHoursDto(GarageBusinessHoursEntity h) {
    return new BusinessHours(h.getId(), h.getDayOfWeek(), h.getOpenTime(), h.getCloseTime());
  }

  public Closure toClosureDto(GarageClosureEntity c) {
    return new Closure(c.getId(), c.getStartDate(), c.getEndDate(), c.getReason());
  }

  public GarageSettingsDTO toDto(GarageEntity g, List<GarageBusinessHoursEntity> hours, List<GarageClosureEntity> closures) {
    return new GarageSettingsDTO(g.getId(), g.getName(), g.getPhone(), g.getEmail(), g.getAddressLine1(), g.getAddressLine2(), g.getCity(), g.getCounty(), g.getEircode(), g.getTimezone(), g.getCurrency(), g.getLabourRateCents(), g.getLatitude(), g.getLongitude(), g.getMaxDailyCapacity(), g.getLeadTimeHours(), g.getActive(), hours.stream().map(this::toHoursDto).toList(), closures.stream().map(this::toClosureDto).toList(), g.getDeletedAt() != null, g.getDeletedAt());
  }

  public PublicGarageDTO toPublic(GarageEntity g, List<GarageBusinessHoursEntity> hours, List<PublicServiceDTO> services) {
    return new PublicGarageDTO(g.getName(), g.getPhone(), g.getAddressLine1(), g.getAddressLine2(), g.getCity(), g.getCounty(), g.getEircode(), g.getTimezone(), g.getCurrency(), hours.stream()
        .map(row -> new BusinessHours(null, row.getDayOfWeek(), row.getOpenTime(), row.getCloseTime()))
        .toList(), services);
  }
}
