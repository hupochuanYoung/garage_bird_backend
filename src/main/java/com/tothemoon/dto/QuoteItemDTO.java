package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record QuoteItemDTO(
    Long id,
    Long serviceId,
    String description,
    Integer quantityHundredths,
    ItemUnit unit,
    Long unitPriceCents,
    Integer vatRateBp,
    Long lineTotalCents) {}
