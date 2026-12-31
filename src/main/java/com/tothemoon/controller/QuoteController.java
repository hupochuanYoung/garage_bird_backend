package com.tothemoon.controller;

import java.time.Instant;
import com.tothemoon.access.*;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.quote.QuoteActionDTO;
import com.tothemoon.dto.quote.QuoteDTO;
import com.tothemoon.enums.*;
import com.tothemoon.service.QuoteService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/garages/{garageId}")
public class QuoteController {
  private final QuoteService service;
  private final CurrentUser user;

  public QuoteController(QuoteService service, CurrentUser user) {
    this.service = service;
    this.user = user;
  }

  @GetMapping("/quotes")
  @RequireStaff
  public PageDTO<QuoteDTO> list(@PathVariable long garageId, @RequestParam(required = false) QuoteType type,
      @RequestParam(required = false) IntakeSource source, @RequestParam(required = false) String search, @RequestParam(name = "status", required = false) List<QuoteStatus> statuses,
      @RequestParam(required = false) Instant createdFrom, @RequestParam(required = false) Instant createdBefore,
      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return service.quotes(garageId, type, source, search, statuses, createdFrom, createdBefore, page, size);
  }

  @GetMapping("/quotes/{id}")
  @RequireStaff
  public QuoteDTO get(@PathVariable long garageId, @PathVariable long id,
      @RequestParam(required = false) Integer revision) {
    return service.quote(garageId, id, revision);
  }

  @PostMapping("/quotes")
  @RequireStaff
  public ResponseEntity<QuoteDTO> create(@PathVariable long garageId,
      @RequestParam(defaultValue = "false") boolean publish, @Valid @RequestBody QuoteDTO in) {
    return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
      .body(service.createQuote(garageId, in, publish));
  }

  @PutMapping("/quotes/{id}")
  @RequireStaff
  public ResponseEntity<QuoteDTO> update(@PathVariable long garageId, @PathVariable long id,
      @RequestParam(defaultValue = "false") boolean publish, @Valid @RequestBody QuoteDTO in) {
    return ResponseEntity.status(HttpStatus.OK).cacheControl(CacheControl.noStore())
      .body(service.updateQuote(garageId, id, in, publish));
  }

  @PostMapping("/quotes/{id}/actions")
  @RequireStaff
  public ResponseEntity<QuoteDTO> action(@PathVariable long garageId, @PathVariable long id, @Valid @RequestBody QuoteActionDTO in) {
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.action(garageId, id, in, user.name()));
  }

  @DeleteMapping("/quotes")
  @RequireGarageAdmin
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable long garageId, @RequestParam List<Long> ids) {
    service.deleteQuotes(garageId, ids);
  }
}
