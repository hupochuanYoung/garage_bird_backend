package com.tothemoon.controller;

import com.tothemoon.config.StaffAccess;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.vehicle.CustomerVehicleDTO;
import com.tothemoon.dto.vehicle.CustomerVehicleInputDTO;
import com.tothemoon.dto.vehicle.VehicleDTO;
import com.tothemoon.dto.vehicle.VehicleInputDTO;
import com.tothemoon.service.ProfileService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/garages/{garageId}/vehicles")
public class VehicleController {
  private final ProfileService service;
  private final StaffAccess access;

  public VehicleController(ProfileService service, StaffAccess access) {
    this.service = service;
    this.access = access;
  }

  @GetMapping("")
  public PageDTO<VehicleDTO> list(@PathVariable long garageId, HttpServletRequest request, @RequestParam(required = false) String search, @RequestParam(required = false) Long customerId, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    access.require(request, garageId);
    return service.vehicles(garageId, search, customerId, page, size);
  }

  @GetMapping("/{id}")
  public VehicleDTO get(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id) {
    access.require(request, garageId);
    return service.vehicle(garageId, id);
  }

  @PostMapping("")
  @ResponseStatus(HttpStatus.CREATED)
  public VehicleDTO create(@PathVariable long garageId, HttpServletRequest request, @Valid @RequestBody VehicleInputDTO in) {
    access.require(request, garageId);
    return service.create(garageId, in);
  }

  @PutMapping("/{id}")
  public VehicleDTO update(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id, @Valid @RequestBody VehicleInputDTO in) {
    access.require(request, garageId);
    return service.update(garageId, id, in);
  }

  @GetMapping("/{id}/customers")
  public List<CustomerVehicleDTO> links(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id) {
    access.require(request, garageId);
    return service.links(garageId, id);
  }

  @PutMapping("/{id}/customers/{customerId}")
  public CustomerVehicleDTO link(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id, @PathVariable long customerId, @Valid @RequestBody CustomerVehicleInputDTO in) {
    access.require(request, garageId);
    return service.link(garageId, id, customerId, in);
  }

  @DeleteMapping("/{id}/customers/{customerId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void unlink(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id, @PathVariable long customerId) {
    access.require(request, garageId);
    service.unlink(garageId, id, customerId);
  }
}
