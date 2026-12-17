package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record QuoteItemInputDTO(
    Long serviceId,
    @NotBlank @Size(max = 500) String description,
    @NotNull @Min(1) Integer quantityHundredths,
    @NotNull ItemUnit unit,
    @NotNull @Min(0) Long unitPriceCents,
    @NotNull @Min(0) Integer vatRateBp) {}
