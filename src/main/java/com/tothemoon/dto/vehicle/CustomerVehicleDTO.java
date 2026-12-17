package com.tothemoon.dto.vehicle;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tothemoon.enums.VehicleRelationship;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CustomerVehicleDTO(
  Long customerId,
  Long vehicleId,
  VehicleRelationship relationship
) {
}
