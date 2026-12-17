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

public record GarageServiceDTO(
    Long id,
    String name,
    String description,
    ServiceCategory category,
    PricingType pricingType,
    Long defaultPriceCents,
    ItemUnit unit,
    Integer estimatedMinutes,
    ServiceOrigin origin,
    Boolean active,
    Boolean visibleOnline,
    Boolean bookableOnline) {}
