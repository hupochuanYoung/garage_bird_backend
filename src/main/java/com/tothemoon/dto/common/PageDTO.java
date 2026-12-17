package com.tothemoon.dto.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PageDTO<T>(
  @Valid List<T> items,
  int page,
  int size,
  long totalElements,
  int totalPages
) {
}
