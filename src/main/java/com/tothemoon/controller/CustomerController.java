package com.tothemoon.controller;

import com.tothemoon.config.StaffAccess;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.customer.CustomerDTO;
import com.tothemoon.dto.customer.CustomerInputDTO;
import com.tothemoon.service.ProfileService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/garages/{garageId}/customers")
public class CustomerController {
  private final ProfileService service;
  private final StaffAccess access;

  public CustomerController(ProfileService service, StaffAccess access) {
    this.service = service;
    this.access = access;
  }

  @GetMapping("")
  public PageDTO<CustomerDTO> list(@PathVariable long garageId, HttpServletRequest request, @RequestParam(required = false) String search, @RequestParam(required = false) Boolean archived, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    access.require(request, garageId);
    return service.customers(garageId, search, archived, page, size);
  }

  @GetMapping("/{id}")
  public CustomerDTO get(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id) {
    access.require(request, garageId);
    return service.customer(garageId, id);
  }

  @PostMapping("")
  @ResponseStatus(HttpStatus.CREATED)
  public CustomerDTO create(@PathVariable long garageId, HttpServletRequest request, @Valid @RequestBody CustomerInputDTO in) {
    access.require(request, garageId);
    return service.create(garageId, in);
  }

  @PutMapping("/{id}")
  public CustomerDTO update(@PathVariable long garageId, HttpServletRequest request, @PathVariable long id, @Valid @RequestBody CustomerInputDTO in) {
    access.require(request, garageId);
    return service.update(garageId, id, in);
  }
}
