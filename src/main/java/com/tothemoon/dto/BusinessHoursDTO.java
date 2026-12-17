package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record BusinessHoursDTO(
    Long id,
    Integer dayOfWeek,
    LocalTime openTime,
    LocalTime closeTime) {}
