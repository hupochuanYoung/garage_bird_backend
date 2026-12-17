package com.tothemoon.dto.garage;

import com.tothemoon.dto.garage.GarageDTO.BusinessHoursDTO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.List;

public record GarageInputDTO(
  String name,
  String phone,
  @Email String email,
  String addressLine1,
  String addressLine2,
  String city,
  String county,
  String eircode,
  String timezone,
  String currency,
  BigDecimal latitude,
  BigDecimal longitude,
  @PositiveOrZero Integer maxDailyCapacity,
  @PositiveOrZero Integer leadTimeHours,
  Boolean active,
  @Valid List<BusinessHoursDTO> businessHours
) {
}
