package com.tothemoon.controller;

import com.tothemoon.access.*;
import com.tothemoon.dto.dashboard.DashboardDTO;
import com.tothemoon.service.JobService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/garages/{garageId}/dashboard")
public class DashboardController {
  private final JobService service;

  public DashboardController(JobService service) {
    this.service = service;
  }

  @GetMapping("")
  @RequireStaff
  public DashboardDTO dashboard(@PathVariable long garageId) {
    return service.dashboard(garageId);
  }
}
