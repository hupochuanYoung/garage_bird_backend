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

/** Used for new items (id null) and for editing/cancelling existing ones (id set). */
public record JobItemInputDTO(
    Long id,
    Long serviceId,
    @NotBlank @Size(max = 500) String description,
    @NotNull JobItemType itemType,
    @NotNull @Min(1) Integer quantityHundredths,
    @NotNull ItemUnit unit,
    @Min(0) Long unitPriceCents,
    @Min(0) Integer vatRateBp,
    String note,
    boolean cancelled) {}
