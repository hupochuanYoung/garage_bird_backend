package com.tothemoon.controller;

import com.tothemoon.config.StaffAccess;
import com.tothemoon.dto.service.ServiceDTO;
import com.tothemoon.dto.service.ServiceInputDTO;
import com.tothemoon.enums.ServiceCategory;
import com.tothemoon.service.ProfileService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/garages/{garageId}/services")
public class GarageServiceController {
  private final ProfileService service;
  private final StaffAccess access;

  public GarageServiceController(ProfileService service, StaffAccess access) {
    this.service = service;
    this.access = access;
  }

  @GetMapping("")
  public List<ServiceDTO> list(@PathVariable long garageId, HttpServletRequest request, @RequestParam(required = false) String search, @RequestParam(required = false) ServiceCategory category, @RequestParam(required = false) Boolean active) {
    access.require(request, garageId);
    return service.services(garageId, search, category, active);
  }

  @GetMapping("/{id}")
  public ServiceDTO get(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id) {
    access.require(request, garageId);
    return service.service(garageId, id);
  }

  @PostMapping("")
  @ResponseStatus(HttpStatus.CREATED)
  public ServiceDTO create(@PathVariable long garageId, HttpServletRequest request, @Valid @RequestBody ServiceInputDTO in) {
    access.require(request, garageId);
    return service.create(garageId, in);
  }

  @PutMapping("/{id}")
  public ServiceDTO update(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id, @Valid @RequestBody ServiceInputDTO in) {
    access.require(request, garageId);
    return service.update(garageId, id, in);
  }
}
