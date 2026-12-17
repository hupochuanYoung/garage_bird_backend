package com.tothemoon.controller;

import com.tothemoon.access.*;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.vehicle.CustomerVehicleDTO;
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

  public VehicleController(ProfileService service) {
    this.service = service;
  }

  @GetMapping("")
  @RequireStaff
  public PageDTO<VehicleDTO> list(@PathVariable long garageId, @RequestParam(required = false) String search, @RequestParam(required = false) Long customerId, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return service.vehicles(garageId, search, customerId, page, size);
  }

  @GetMapping("/{id}")
  @RequireStaff
  public VehicleDTO get(@PathVariable long garageId, @PathVariable long id) {
    return service.vehicle(garageId, id);
  }

  @PostMapping("")
  @ResponseStatus(HttpStatus.CREATED)
  @RequireStaff
  public VehicleDTO create(@PathVariable long garageId, @Valid @RequestBody VehicleDTO in) {
    return service.create(garageId, in);
  }

  @PutMapping("/{id}")
  @RequireStaff
  public VehicleDTO update(@PathVariable long garageId, @PathVariable long id, @Valid @RequestBody VehicleDTO in) {
    return service.update(garageId, id, in);
  }

  @GetMapping("/{id}/customers")
  @RequireStaff
  public List<CustomerVehicleDTO> links(@PathVariable long garageId, @PathVariable long id) {
    return service.links(garageId, id);
  }

  @PutMapping("/{id}/customers/{customerId}")
  @RequireStaff
  public CustomerVehicleDTO link(@PathVariable long garageId, @PathVariable long id, @PathVariable long customerId, @Valid @RequestBody CustomerVehicleDTO in) {
    return service.link(garageId, id, customerId, in);
  }

  @DeleteMapping("/{id}/customers/{customerId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @RequireStaff
  public void unlink(@PathVariable long garageId, @PathVariable long id, @PathVariable long customerId) {
    service.unlink(garageId, id, customerId);
  }
}
