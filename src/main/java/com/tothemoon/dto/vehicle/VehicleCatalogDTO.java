package com.tothemoon.dto.vehicle;

import java.util.List;

public record VehicleCatalogDTO(List<Make> makes) {
  public record Make(String name, String icon, List<String> aliases, List<String> models) {}
}
