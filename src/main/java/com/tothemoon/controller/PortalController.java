package com.tothemoon.controller;

import com.tothemoon.dto.portal.AvailabilityDTO;
import com.tothemoon.dto.portal.PublicGarageDTO;
import com.tothemoon.dto.portal.PublicQuoteDTO;
import com.tothemoon.dto.portal.PublicRequestReceiptDTO;
import com.tothemoon.dto.request.RequestInputDTO;
import com.tothemoon.service.GarageService;
import com.tothemoon.service.RequestQuoteService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/public")
public class PortalController {
  private final GarageService garages;
  private final RequestQuoteService workflow;

  public PortalController(GarageService garages, RequestQuoteService workflow) {
    this.garages = garages;
    this.workflow = workflow;
  }

  @GetMapping("/garages/{publicGarage}")
  public PublicGarageDTO profile(@PathVariable long publicGarage) {
    return garages.profile(publicGarage);
  }

  @GetMapping("/garages/{publicGarage}/availability")
  public List<AvailabilityDTO> availability(@PathVariable long publicGarage, @RequestParam LocalDate from, @RequestParam LocalDate to) {
    return garages.availability(publicGarage, from, to, true);
  }

  @PostMapping("/garages/{publicGarage}/requests")
  @ResponseStatus(HttpStatus.CREATED)
  public PublicRequestReceiptDTO submit(@PathVariable long publicGarage, @Valid @RequestBody RequestInputDTO in) {
    return workflow.submitPublic(publicGarage, in);
  }

  private ResponseEntity<PublicQuoteDTO> quote(String token, Boolean accept) {
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("Referrer-Policy", "no-referrer").body(workflow.publicQuote(token, accept));
  }

  @GetMapping("/quotes/{token}")
  public ResponseEntity<PublicQuoteDTO> get(@PathVariable String token) {
    return quote(token, null);
  }

  @PostMapping("/quotes/{token}/accept")
  public ResponseEntity<PublicQuoteDTO> accept(@PathVariable String token) {
    return quote(token, true);
  }

  @PostMapping("/quotes/{token}/decline")
  public ResponseEntity<PublicQuoteDTO> decline(@PathVariable String token) {
    return quote(token, false);
  }
}
