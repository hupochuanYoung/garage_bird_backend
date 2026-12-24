package com.tothemoon.controller;

import com.tothemoon.access.*;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.customer.CustomerDTO;
import com.tothemoon.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/garages/{garageId}/customers")
public class CustomerController {
  private final ProfileService service;

  public CustomerController(ProfileService service) {
    this.service = service;
  }

  @GetMapping("")
  @RequireStaff
  public PageDTO<CustomerDTO> list(@PathVariable long garageId, @RequestParam(required = false) String search, @RequestParam(required = false) Boolean archived, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return service.customers(garageId, search, archived, page, size);
  }

  @GetMapping("/{id}")
  @RequireStaff
  public CustomerDTO get(@PathVariable long garageId, @PathVariable long id) {
    return service.customer(garageId, id);
  }

  @PutMapping("/{id}")
  @RequireStaff
  public CustomerDTO update(@PathVariable long garageId, @PathVariable long id, @Valid @RequestBody CustomerDTO in) {
    return service.update(garageId, id, in);
  }
}
