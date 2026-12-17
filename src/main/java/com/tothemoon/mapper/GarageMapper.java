package com.tothemoon.mapper;

import com.tothemoon.dto.garage.GarageClosureDTO;
import com.tothemoon.dto.garage.GarageDTO;
import com.tothemoon.dto.garage.GarageDTO.BusinessHoursDTO;
import com.tothemoon.dto.portal.PublicGarageDTO;
import com.tothemoon.dto.portal.PublicGarageDTO.PublicServiceDTO;
import com.tothemoon.entity.GarageBusinessHoursEntity;
import com.tothemoon.entity.GarageClosureEntity;
import com.tothemoon.entity.GarageEntity;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class GarageMapper {
  public BusinessHoursDTO toHoursDto(GarageBusinessHoursEntity h) {
    return new BusinessHoursDTO(h.getDayOfWeek(), h.getOpenTime(), h.getCloseTime());
  }

  public GarageClosureDTO toClosureDto(GarageClosureEntity c) {
    return new GarageClosureDTO(c.getId(), c.getStartDate(), c.getEndDate(), c.getReason());
  }

  public GarageDTO toDto(GarageEntity g, List<GarageBusinessHoursEntity> hours) {
    return new GarageDTO(g.getId(), g.getName(), g.getPhone(), g.getEmail(), g.getAddressLine1(), g.getAddressLine2(), g.getCity(), g.getCounty(), g.getEircode(), g.getTimezone(), g.getCurrency(), g.getLatitude(), g.getLongitude(), g.getMaxDailyCapacity(), g.getLeadTimeHours(), g.getActive(), hours.stream().map(this::toHoursDto).toList());
  }

  public PublicGarageDTO toPublic(GarageEntity g, List<GarageBusinessHoursEntity> hours, List<PublicServiceDTO> services) {
    return new PublicGarageDTO(g.getName(), g.getPhone(), g.getAddressLine1(), g.getAddressLine2(), g.getCity(), g.getCounty(), g.getEircode(), g.getTimezone(), g.getCurrency(), hours.stream().map(this::toHoursDto).toList(), services);
  }
}
