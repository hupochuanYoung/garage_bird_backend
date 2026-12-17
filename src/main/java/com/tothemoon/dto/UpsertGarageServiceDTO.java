package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record UpsertGarageServiceDTO(
    @NotBlank @Size(max = 160) String name,
    String description,
    ServiceCategory category,
    @NotNull PricingType pricingType,
    @Min(0) Long defaultPriceCents,
    @Min(0) Integer defaultVatRateBp,
    ItemUnit unit,
    @Min(0) Integer estimatedMinutes,
    Boolean visibleOnline,
    Boolean bookableOnline,
    Boolean active,
    Integer sortOrder) {}
