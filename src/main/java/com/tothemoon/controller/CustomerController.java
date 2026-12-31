package com.tothemoon.controller;

import com.tothemoon.access.*;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.customer.CustomerDTO;
import com.tothemoon.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/garages/{garageId}/customers")
public class CustomerController {
  private final ProfileService service;
  private final CurrentUser user;

  public CustomerController(ProfileService service, CurrentUser user) {
    this.user = user;
    this.service = service;
  }

  @GetMapping("")
  @RequireStaff
  public PageDTO<CustomerDTO> list(@PathVariable long garageId, @RequestParam(required = false) String search, @RequestParam(required = false) Boolean deleted, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    if (Boolean.TRUE.equals(deleted) && !user.isAdmin(garageId))
      throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
    return service.customers(garageId, search, deleted, page, size);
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

  @DeleteMapping
  @RequireGarageAdmin
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable long garageId, @RequestParam List<Long> ids) {
    service.deleteCustomers(garageId, ids);
  }
}
