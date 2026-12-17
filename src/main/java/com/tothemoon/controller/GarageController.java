package com.tothemoon.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.tothemoon.config.PatchBody;
import com.tothemoon.access.*;
import com.tothemoon.dto.garage.GarageClosureDTO;
import com.tothemoon.dto.garage.GarageDTO;
import com.tothemoon.dto.portal.AvailabilityDTO;
import com.tothemoon.service.GarageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/garages/{garageId}")
public class GarageController {
  private final GarageService service;
  private final PatchBody patch;

  public GarageController(GarageService service, PatchBody patch) {
    this.service = service;
    this.patch = patch;
  }

  @GetMapping("/settings")
  @RequireGarageAdmin
  public GarageDTO settings(@PathVariable long garageId) {
    return service.settings(garageId);
  }

  @PatchMapping("/settings")
  @RequireGarageAdmin
  public GarageDTO update(@PathVariable long garageId, @RequestBody JsonNode body) {
    return service.update(garageId, patch.read(body, GarageDTO.class), patch.fields(body));
  }

  @GetMapping("/closures")
  @RequireStaff
  public List<GarageClosureDTO> closures(@PathVariable long garageId, @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to) {
    return service.closures(garageId, from, to);
  }

  @PostMapping("/closures")
  @ResponseStatus(HttpStatus.CREATED)
  @RequireGarageAdmin
  public GarageClosureDTO createClosure(@PathVariable long garageId, @Valid @RequestBody GarageClosureDTO in) {
    return service.closure(garageId, in);
  }

  @DeleteMapping("/closures/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @RequireGarageAdmin
  public void deleteClosure(@PathVariable long garageId, @PathVariable long id) {
    service.removeClosure(garageId, id);
  }

  @GetMapping("/availability")
  @RequireStaff
  public List<AvailabilityDTO> availability(@PathVariable long garageId, @RequestParam LocalDate from, @RequestParam LocalDate to) {
    return service.availability(garageId, from, to, false);
  }
}
