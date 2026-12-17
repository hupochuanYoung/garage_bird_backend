package com.tothemoon.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

public record PageDTO<T>(List<T> items, int page, int size, long totalElements, int totalPages) {

  public static <E, T> PageDTO<T> of(Page<E> page, Function<E, T> mapper) {
    return new PageDTO<>(
        page.getContent().stream().map(mapper).toList(),
        page.getNumber(),
        page.getSize(),
        page.getTotalElements(),
        page.getTotalPages());
  }
}
