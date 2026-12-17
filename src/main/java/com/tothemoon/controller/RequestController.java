package com.tothemoon.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.tothemoon.config.PatchBody;
import com.tothemoon.config.StaffAccess;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.request.RequestDTO;
import com.tothemoon.dto.request.RequestInputDTO;
import com.tothemoon.dto.request.RequestUpdateDTO;
import com.tothemoon.enums.RequestSource;
import com.tothemoon.enums.RequestStatus;
import com.tothemoon.enums.RequestType;
import com.tothemoon.service.RequestQuoteService;
import com.tothemoon.service.TenantData;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/garages/{garageId}/requests")
public class RequestController {
  private final RequestQuoteService service;
  private final StaffAccess access;
  private final PatchBody patch;

  public RequestController(RequestQuoteService service, StaffAccess access, PatchBody patch) {
    this.service = service;
    this.access = access;
    this.patch = patch;
  }

  @GetMapping("")
  public PageDTO<RequestDTO> list(@PathVariable long garageId, HttpServletRequest request, @RequestParam(required = false) String search, @RequestParam(required = false) RequestType type, @RequestParam(required = false) RequestStatus status, @RequestParam(required = false) String displayStatus, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    access.require(request, garageId);
    return service.requests(garageId, search, type, status, displayStatus, page, size);
  }

  @GetMapping("/{id}")
  public RequestDTO get(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id) {
    access.require(request, garageId);
    return service.getRequest(garageId, id);
  }

  @PostMapping("")
  @ResponseStatus(HttpStatus.CREATED)
  public RequestDTO submit(@PathVariable long garageId, HttpServletRequest request, @RequestParam(defaultValue = "APP") RequestSource source, @Valid @RequestBody RequestInputDTO in) {
    access.require(request, garageId);
    TenantData.require(source != RequestSource.WEBSITE, "Website source is reserved");
    return service.submit(garageId, in, source, false);
  }

  @PatchMapping("/{id}")
  public RequestDTO update(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id, @RequestBody JsonNode body) {
    access.require(request, garageId);
    return service.updateRequest(garageId, id, patch.read(body, RequestUpdateDTO.class), patch.fields(body));
  }
}
