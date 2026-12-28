package com.tothemoon.controller;

import com.tothemoon.access.*;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.vehicle.VehicleCatalogDTO;
import com.tothemoon.dto.vehicle.VehicleDTO;
import com.tothemoon.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/garages/{garageId}/vehicles")
public class VehicleController {
  private final ProfileService service;
  private final CurrentUser user;

  public VehicleController(ProfileService service, CurrentUser user) {
    this.user = user;
    this.service = service;
  }

  @GetMapping("")
  @RequireStaff
  public PageDTO<VehicleDTO> list(@PathVariable long garageId, @RequestParam(required = false) String search, @RequestParam(required = false) Long customerId, @RequestParam(required = false) Boolean deleted, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    if (Boolean.TRUE.equals(deleted) && !user.isAdmin(garageId))
      throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
    return service.vehicles(garageId, search, customerId, deleted, page, size);
  }

  @GetMapping("/catalog")
  @RequireStaff
  public VehicleCatalogDTO catalog(@PathVariable long garageId) {
    return service.vehicleCatalog();
  }

  @GetMapping("/{id}")
  @RequireStaff
  public VehicleDTO get(@PathVariable long garageId, @PathVariable long id) {
    return service.vehicle(garageId, id);
  }

  @PutMapping("/{id}")
  @RequireStaff
  public VehicleDTO update(@PathVariable long garageId, @PathVariable long id, @Valid @RequestBody VehicleDTO in) {
    return service.update(garageId, id, in);
  }

  @DeleteMapping
  @RequireGarageAdmin
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable long garageId, @RequestParam List<Long> ids) {
    service.deleteVehicles(garageId, ids);
  }
}
