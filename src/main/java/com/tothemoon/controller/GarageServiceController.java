package com.tothemoon.controller;

import com.tothemoon.access.*;
import com.tothemoon.dto.service.ServiceDTO;
import com.tothemoon.enums.ServiceCategory;
import com.tothemoon.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/garages/{garageId}/services")
public class GarageServiceController {
  private final ProfileService service;

  public GarageServiceController(ProfileService service) {
    this.service = service;
  }

  @GetMapping("")
  @RequireStaff
  public List<ServiceDTO> list(@PathVariable long garageId, @RequestParam(required = false) String search, @RequestParam(required = false) ServiceCategory category, @RequestParam(required = false) Boolean active) {
    return service.services(garageId, search, category, active);
  }

  @PostMapping("")
  @ResponseStatus(HttpStatus.CREATED)
  @RequireStaff
  public ServiceDTO create(@PathVariable long garageId, @Valid @RequestBody ServiceDTO in) {
    return service.create(garageId, in);
  }

  @PutMapping("/{id}")
  @RequireStaff
  public ServiceDTO update(@PathVariable long garageId, @PathVariable long id, @Valid @RequestBody ServiceDTO in) {
    return service.update(garageId, id, in);
  }

  @DeleteMapping
  @RequireGarageAdmin
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable long garageId, @RequestParam List<Long> ids) {
    service.deleteServices(garageId, ids);
  }
}
