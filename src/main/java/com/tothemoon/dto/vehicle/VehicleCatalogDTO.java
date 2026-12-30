package com.tothemoon.dto.vehicle;

import java.util.List;

public record VehicleCatalogDTO(List<Make> makes) {
  public record Make(Long id, String name, String icon, List<String> aliases, List<Model> models) {}
  public record Model(Long id, String name) {}
}
