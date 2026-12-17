package com.tothemoon.controller;

import com.tothemoon.config.StaffAccess;
import com.tothemoon.dto.dashboard.DashboardDTO;
import com.tothemoon.service.JobService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/garages/{garageId}/dashboard")
public class DashboardController {
  private final JobService service;
  private final StaffAccess access;

  public DashboardController(JobService service, StaffAccess access) {
    this.service = service;
    this.access = access;
  }

  @GetMapping("")
  public DashboardDTO dashboard(@PathVariable long garageId, HttpServletRequest request) {
    access.require(request, garageId);
    return service.dashboard(garageId);
  }
}
