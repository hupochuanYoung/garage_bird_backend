package com.tothemoon.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class BusinessConflict extends ResponseStatusException {
  public BusinessConflict(String code, String message) {
    super(HttpStatus.CONFLICT, message);
    getBody().setProperty("code", code);
  }

  public BusinessConflict with(String property, Object value) {
    getBody().setProperty(property, value);
    return this;
  }
}
