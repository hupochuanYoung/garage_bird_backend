package com.tothemoon.dto.vehicle;

import com.tothemoon.enums.VehicleRelationship;
import jakarta.validation.constraints.NotNull;

public record CustomerVehicleInputDTO(
  @NotNull VehicleRelationship relationship
) {
}
