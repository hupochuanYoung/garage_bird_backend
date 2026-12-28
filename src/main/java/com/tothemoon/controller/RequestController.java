package com.tothemoon.controller;

import java.time.Instant;
import com.tothemoon.access.*;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.request.RequestDTO;
import com.tothemoon.dto.request.RequestUpdateDTO;
import com.tothemoon.enums.RequestSource;
import com.tothemoon.enums.RequestStatus;
import com.tothemoon.enums.RequestType;
import com.tothemoon.service.RequestQuoteService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/garages/{garageId}/requests")
public class RequestController {
  private final RequestQuoteService service;

  public RequestController(RequestQuoteService service) {
    this.service = service;
  }

  @GetMapping("")
  @RequireStaff
  public PageDTO<RequestDTO> list(@PathVariable long garageId, @RequestParam(required = false) String search, @RequestParam(required = false) RequestType type, @RequestParam(required = false) RequestStatus status, @RequestParam(required = false) String displayStatus,
      @RequestParam(required = false) Instant createdFrom, @RequestParam(required = false) Instant createdBefore,
      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return service.requests(garageId, search, type, status, displayStatus, createdFrom, createdBefore, page, size);
  }

  @GetMapping("/{id}")
  @RequireStaff
  public RequestDTO get(@PathVariable long garageId, @PathVariable long id) {
    return service.getRequest(garageId, id);
  }

  @PostMapping("")
  @ResponseStatus(HttpStatus.CREATED)
  @RequireStaff
  public RequestDTO submit(@PathVariable long garageId, @RequestParam(defaultValue = "APP") RequestSource source, @Valid @RequestBody RequestDTO requestDTO) {
    return service.submit(garageId, requestDTO, source, false);
  }

  @PatchMapping("/{id}")
  @RequireStaff
  public RequestDTO update(@PathVariable long garageId, @PathVariable long id, @Valid @RequestBody RequestUpdateDTO requestUpdateDTO) {
    return service.updateRequest(garageId, id, requestUpdateDTO);
  }

  @DeleteMapping
  @RequireGarageAdmin
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable long garageId, @RequestParam List<Long> ids) {
    service.deleteRequests(garageId, ids);
  }
}
