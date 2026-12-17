package com.tothemoon.dto.garage;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record GarageClosureInputDTO(
  @NotNull LocalDate startDate,
  @NotNull LocalDate endDate,
  String reason
) {
}
