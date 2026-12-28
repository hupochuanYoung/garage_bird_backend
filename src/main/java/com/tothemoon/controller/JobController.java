package com.tothemoon.controller;

import com.tothemoon.access.*;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.job.*;
import com.tothemoon.enums.JobStage;
import com.tothemoon.service.JobService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/garages/{garageId}/jobs")
public class JobController {
  private final JobService service;
  private final CurrentUser user;

  public JobController(JobService service, CurrentUser user) {
    this.service = service;
    this.user = user;
  }

  @GetMapping("")
  @RequireStaff
  public PageDTO<JobDTO> list(@PathVariable long garageId, @RequestParam(required = false) LocalDate date, @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to, @RequestParam(required = false) List<JobStage> stage, @RequestParam(required = false) Long customerId, @RequestParam(required = false) Long vehicleId, @RequestParam(required = false) String search, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return service.jobs(garageId, date, from, to, stage, customerId, vehicleId, search, page, size);
  }

  @GetMapping("/lookup")
  @RequireStaff
  public JobLookupDTO lookup(@PathVariable long garageId, @RequestParam JobLookupDTO.Field type, @RequestParam String q) {
    return service.lookup(garageId, type, q);
  }

  @GetMapping("/board")
  @RequireStaff
  public JobBoardDTO board(@PathVariable long garageId, @RequestParam LocalDate date,
                           @RequestParam(required = false) LocalDate timelineCenter) {
    return service.board(garageId, date, timelineCenter == null ? date : timelineCenter);
  }

  @GetMapping("/{id}")
  @RequireStaff
  public JobDTO get(@PathVariable long garageId, @PathVariable long id) {
    return service.get(garageId, id);
  }

  @PostMapping("")
  @RequireStaff
  public ResponseEntity<JobDTO> create(@PathVariable long garageId, @RequestHeader(value = "Idempotency-Key", required = false) String key, @Valid @RequestBody CreateJobDTO in) {
    var result = service.create(garageId, in, key, user.name(), user.isAdmin(garageId));
    return ResponseEntity.status(result.created() ? 201 : 200).body(result.job());
  }

  @PatchMapping("/{id}")
  @RequireStaff
  public JobDTO update(@PathVariable long garageId, @PathVariable long id, @Valid @RequestBody JobDTO jobDTO) {
    return service.update(garageId, id, jobDTO);
  }

  @PostMapping("/{id}/reschedule")
  @RequireStaff
  public JobDTO reschedule(@PathVariable long garageId, @PathVariable long id, @Valid @RequestBody JobScheduleDTO in) {
    return service.reschedule(garageId, id, in, user.isAdmin(garageId));
  }

  @PostMapping("/{id}/stage")
  @RequireStaff
  public JobDTO stage(@PathVariable long garageId, @PathVariable long id, @Valid @RequestBody JobStageDTO in) {
    return service.stage(garageId, id, in, user.name(), user.isAdmin(garageId));
  }

  @DeleteMapping
  @RequireGarageAdmin
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable long garageId, @RequestParam List<Long> ids) {
    service.deleteJobs(garageId, ids);
  }
}
