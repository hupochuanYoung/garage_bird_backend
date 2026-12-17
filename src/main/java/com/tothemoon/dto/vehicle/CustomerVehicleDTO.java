package com.tothemoon.dto.vehicle;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tothemoon.enums.VehicleRelationship;
import jakarta.validation.constraints.NotNull;

/**
 * Used as both response and link request body; on input customerId/vehicleId come from the path and are ignored.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CustomerVehicleDTO(
  Long customerId,
  Long vehicleId,
  @NotNull VehicleRelationship relationship
) {
}
