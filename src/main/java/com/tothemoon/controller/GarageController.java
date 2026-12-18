package com.tothemoon.controller;

import com.tothemoon.access.*;
import com.tothemoon.dto.dashboard.DashboardDTO;
import com.tothemoon.dto.garage.GarageSettingsDTO;
import com.tothemoon.dto.portal.AvailabilityDTO;
import com.tothemoon.service.GarageService;
import com.tothemoon.service.JobService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/garages/{garageId}")
public class GarageController {
  private final GarageService service;
  private final JobService jobs;

  public GarageController(GarageService service, JobService jobs) {
    this.service = service;
    this.jobs = jobs;
  }

  @GetMapping("/dashboard")
  @RequireStaff
  public DashboardDTO dashboard(@PathVariable long garageId) {
    return jobs.dashboard(garageId);
  }

  @GetMapping("/settings")
  @RequireGarageAdmin
  public GarageSettingsDTO settings(@PathVariable long garageId) {
    return service.settings(garageId);
  }

  @PutMapping("/settings")
  @RequireGarageAdmin
  public GarageSettingsDTO update(@PathVariable long garageId, @Valid @RequestBody GarageSettingsDTO settings) {
    return service.update(garageId, settings);
  }

  @GetMapping("/availability")
  @RequireStaff
  public List<AvailabilityDTO> availability(@PathVariable long garageId, @RequestParam LocalDate from, @RequestParam LocalDate to) {
    return service.availability(garageId, from, to, false);
  }
}
