package com.tothemoon.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.tothemoon.config.PatchBody;
import com.tothemoon.access.*;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.request.RequestDTO;
import com.tothemoon.dto.request.RequestUpdateDTO;
import com.tothemoon.enums.RequestSource;
import com.tothemoon.enums.RequestStatus;
import com.tothemoon.enums.RequestType;
import com.tothemoon.service.RequestQuoteService;
import com.tothemoon.util.Preconditions;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/garages/{garageId}/requests")
public class RequestController {
  private final RequestQuoteService service;
  private final PatchBody patch;

  public RequestController(RequestQuoteService service, PatchBody patch) {
    this.service = service;
    this.patch = patch;
  }

  @GetMapping("")
  @RequireStaff
  public PageDTO<RequestDTO> list(@PathVariable long garageId, @RequestParam(required = false) String search, @RequestParam(required = false) RequestType type, @RequestParam(required = false) RequestStatus status, @RequestParam(required = false) String displayStatus, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return service.requests(garageId, search, type, status, displayStatus, page, size);
  }

  @GetMapping("/{id}")
  @RequireStaff
  public RequestDTO get(@PathVariable long garageId, @PathVariable long id) {
    return service.getRequest(garageId, id);
  }

  @PostMapping("")
  @ResponseStatus(HttpStatus.CREATED)
  @RequireStaff
  public RequestDTO submit(@PathVariable long garageId, @RequestParam(defaultValue = "APP") RequestSource source, @Valid @RequestBody RequestDTO in) {
    Preconditions.require(source != RequestSource.WEBSITE, "Website source is reserved");
    return service.submit(garageId, in, source, false);
  }

  @PatchMapping("/{id}")
  @RequireStaff
  public RequestDTO update(@PathVariable long garageId, @PathVariable long id, @RequestBody JsonNode body) {
    return service.updateRequest(garageId, id, patch.read(body, RequestUpdateDTO.class), patch.fields(body));
  }
}
