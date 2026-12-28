package com.tothemoon.controller;

import com.tothemoon.access.RequireStaff;
import com.tothemoon.service.SoftDeleteService;
import com.tothemoon.service.SoftDeleteService.Target;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/garages/{garageId}")
public class SoftDeleteController {
  private final SoftDeleteService service;

  public SoftDeleteController(SoftDeleteService service) {
    this.service = service;
  }

  @RequireStaff
  @DeleteMapping("/customers")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void customers(@PathVariable long garageId, @RequestParam List<Long> ids) {
    service.delete(garageId, Target.CUSTOMER, ids);
  }

  @RequireStaff
  @DeleteMapping("/vehicles")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void vehicles(@PathVariable long garageId, @RequestParam List<Long> ids) {
    service.delete(garageId, Target.VEHICLE, ids);
  }

  @RequireStaff
  @DeleteMapping("/requests")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void requests(@PathVariable long garageId, @RequestParam List<Long> ids) {
    service.delete(garageId, Target.REQUEST, ids);
  }

  @RequireStaff
  @DeleteMapping("/quotes")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void quotes(@PathVariable long garageId, @RequestParam List<Long> ids) {
    service.delete(garageId, Target.QUOTE, ids);
  }

  @RequireStaff
  @DeleteMapping("/jobs")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void jobs(@PathVariable long garageId, @RequestParam List<Long> ids) {
    service.delete(garageId, Target.JOB, ids);
  }

  @RequireStaff
  @DeleteMapping("/services")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void services(@PathVariable long garageId, @RequestParam List<Long> ids) {
    service.delete(garageId, Target.GARAGE_SERVICE, ids);
  }
}
