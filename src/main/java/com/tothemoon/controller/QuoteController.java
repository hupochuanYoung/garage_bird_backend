package com.tothemoon.controller;

import com.tothemoon.config.StaffAccess;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.quote.QuoteActionDTO;
import com.tothemoon.dto.quote.QuoteDTO;
import com.tothemoon.dto.quote.QuoteInputDTO;
import com.tothemoon.enums.QuoteStatus;
import com.tothemoon.service.RequestQuoteService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/garages/{garageId}")
public class QuoteController {
  private final RequestQuoteService service;
  private final StaffAccess access;

  public QuoteController(RequestQuoteService service, StaffAccess access) {
    this.service = service;
    this.access = access;
  }

  @GetMapping("/quotes")
  public PageDTO<QuoteDTO> list(@PathVariable long garageId, HttpServletRequest request, @RequestParam(required = false) Long requestId, @RequestParam(required = false) QuoteStatus status, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    access.require(request, garageId);
    return service.quotes(garageId, requestId, status, page, size);
  }

  @GetMapping("/quotes/{id}")
  public QuoteDTO get(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id) {
    access.require(request, garageId);
    return service.quote(garageId, id);
  }

  @PostMapping("/requests/{requestId}/quotes")
  @ResponseStatus(HttpStatus.CREATED)
  public QuoteDTO create(@PathVariable long garageId, HttpServletRequest request, @PathVariable long requestId, @Valid @RequestBody QuoteInputDTO in) {
    access.require(request, garageId);
    return service.createQuote(garageId, requestId, in);
  }

  @PutMapping("/quotes/{id}")
  public QuoteDTO update(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id, @Valid @RequestBody QuoteInputDTO in) {
    access.require(request, garageId);
    return service.updateQuote(garageId, id, in);
  }

  @PostMapping("/quotes/{id}/actions")
  public ResponseEntity<QuoteDTO> action(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id, @Valid @RequestBody QuoteActionDTO in) {
    access.require(request, garageId);
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.action(garageId, id, in, request.getUserPrincipal().getName()));
  }
}
