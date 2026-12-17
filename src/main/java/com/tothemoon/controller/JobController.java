package com.tothemoon.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.tothemoon.config.PatchBody;
import com.tothemoon.config.StaffAccess;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.job.*;
import com.tothemoon.dto.job.JobDTO.JobItemDTO;
import com.tothemoon.enums.JobStage;
import com.tothemoon.service.JobService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/garages/{garageId}/jobs")
public class JobController {
  private final JobService service;
  private final StaffAccess access;
  private final PatchBody patch;

  public JobController(JobService service, StaffAccess access, PatchBody patch) {
    this.service = service;
    this.access = access;
    this.patch = patch;
  }

  @GetMapping("")
  public PageDTO<JobDTO> list(@PathVariable long garageId, HttpServletRequest request, @RequestParam(required = false) LocalDate date, @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to, @RequestParam(required = false) List<JobStage> stage, @RequestParam(required = false) Long customerId, @RequestParam(required = false) Long vehicleId, @RequestParam(required = false) String search, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    access.require(request, garageId);
    return service.jobs(garageId, date, from, to, stage, customerId, vehicleId, search, page, size);
  }

  @GetMapping("/{id}")
  public JobDTO get(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id) {
    access.require(request, garageId);
    return service.get(garageId, id);
  }

  @PostMapping("")
  public ResponseEntity<JobDTO> create(@PathVariable long garageId, HttpServletRequest request, @RequestHeader(value = "Idempotency-Key", required = false) String key, @Valid @RequestBody CreateJobDTO in) {
    access.require(request, garageId);
    var result = service.create(garageId, in, key, request.getUserPrincipal().getName(), request.isUserInRole("GARAGE_" + garageId + "_ADMIN"));
    return ResponseEntity.status(result.created() ? 201 : 200).body(result.job());
  }

  @PatchMapping("/{id}")
  public JobDTO update(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id, @RequestBody JsonNode body) {
    access.require(request, garageId);
    return service.update(garageId, id, patch.read(body, JobDTO.class), patch.fields(body));
  }

  @PostMapping("/{id}/reschedule")
  public JobDTO reschedule(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id, @Valid @RequestBody JobScheduleDTO in) {
    access.require(request, garageId);
    return service.reschedule(garageId, id, in, request.isUserInRole("GARAGE_" + garageId + "_ADMIN"));
  }

  @PostMapping("/{id}/stage")
  public JobDTO stage(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id, @Valid @RequestBody JobStageDTO in) {
    access.require(request, garageId);
    return service.stage(garageId, id, in, request.getUserPrincipal().getName(), request.isUserInRole("GARAGE_" + garageId + "_ADMIN"));
  }

  @PatchMapping("/{id}/items")
  public JobDTO items(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id, @RequestBody @Valid List<@Valid JobItemDTO> in) {
    access.require(request, garageId);
    return service.updateItems(garageId, id, in);
  }
}
