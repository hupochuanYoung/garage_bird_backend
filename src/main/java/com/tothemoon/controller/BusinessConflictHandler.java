package com.tothemoon.controller;

import com.tothemoon.service.BusinessConflict;
import org.springframework.core.annotation.Order;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE)
public class BusinessConflictHandler {
  @ExceptionHandler(BusinessConflict.class)
  public ProblemDetail conflict(BusinessConflict error) {
    return error.getBody();
  }
}
