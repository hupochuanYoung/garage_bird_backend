package com.tothemoon.dto.garage;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GarageClosureDTO(
  Long id,
  LocalDate startDate,
  LocalDate endDate,
  String reason
) {
}
