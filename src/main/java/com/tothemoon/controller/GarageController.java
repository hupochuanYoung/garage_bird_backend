package com.tothemoon.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.tothemoon.config.PatchBody;
import com.tothemoon.config.StaffAccess;
import com.tothemoon.dto.garage.GarageClosureDTO;
import com.tothemoon.dto.garage.GarageClosureInputDTO;
import com.tothemoon.dto.garage.GarageDTO;
import com.tothemoon.dto.garage.GarageInputDTO;
import com.tothemoon.dto.portal.AvailabilityDTO;
import com.tothemoon.service.GarageService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/garages/{garageId}")
public class GarageController {
  private final GarageService service;
  private final StaffAccess access;
  private final PatchBody patch;

  public GarageController(GarageService service, StaffAccess access, PatchBody patch) {
    this.service = service;
    this.access = access;
    this.patch = patch;
  }

  @GetMapping("/settings")
  public GarageDTO settings(@PathVariable long garageId, HttpServletRequest request) {
    access.admin(request, garageId);
    return service.settings(garageId);
  }

  @PatchMapping("/settings")
  public GarageDTO update(@PathVariable long garageId, HttpServletRequest request, @RequestBody JsonNode body) {
    access.admin(request, garageId);
    return service.update(garageId, patch.read(body, GarageInputDTO.class), patch.fields(body));
  }

  @GetMapping("/closures")
  public List<GarageClosureDTO> closures(@PathVariable long garageId, HttpServletRequest request, @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to) {
    access.require(request, garageId);
    return service.closures(garageId, from, to);
  }

  @PostMapping("/closures")
  @ResponseStatus(HttpStatus.CREATED)
  public GarageClosureDTO createClosure(@PathVariable long garageId, HttpServletRequest request, @Valid @RequestBody GarageClosureInputDTO in) {
    access.admin(request, garageId);
    return service.closure(garageId, in);
  }

  @DeleteMapping("/closures/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteClosure(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id) {
    access.admin(request, garageId);
    service.removeClosure(garageId, id);
  }

  @GetMapping("/availability")
  public List<AvailabilityDTO> availability(@PathVariable long garageId, HttpServletRequest request, @RequestParam LocalDate from, @RequestParam LocalDate to) {
    access.require(request, garageId);
    return service.availability(garageId, from, to, false);
  }
}
