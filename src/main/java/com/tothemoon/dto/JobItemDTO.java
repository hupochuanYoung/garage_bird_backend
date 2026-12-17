package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record JobItemDTO(
    Long id,
    Long serviceId,
    String description,
    JobItemType itemType,
    Integer quantityHundredths,
    ItemUnit unit,
    Long unitPriceCents,
    Integer vatRateBp,
    Long lineTotalCents,
    JobItemStatus status,
    String note) {}
