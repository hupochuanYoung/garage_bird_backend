package com.tothemoon.dto.garage;

import com.fasterxml.jackson.annotation.JsonInclude;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GarageClosureDTO(
  Long id,
  @NotNull LocalDate startDate,
  @NotNull LocalDate endDate,
  String reason
) {
}
