package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record RequestItemInputDTO(
    Long serviceId,
    @Size(max = 500) String description,
    @NotNull @Min(1) Integer quantityHundredths,
    String note) {}
