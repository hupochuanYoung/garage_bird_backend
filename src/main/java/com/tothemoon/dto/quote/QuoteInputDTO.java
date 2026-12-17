package com.tothemoon.dto.quote;

import com.tothemoon.enums.ItemUnit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;
import java.util.List;

public record QuoteInputDTO(
  @NotNull @Valid List<QuoteItemInputDTO> items,
  Instant validUntil,
  String customerNote
) {
  public record QuoteItemInputDTO(
    Long serviceId,
    @NotNull @PositiveOrZero Long unitPriceCents,
    @NotNull String description,
    @NotNull @Positive Integer quantityHundredths,
    @NotNull @PositiveOrZero Integer vatRateBp,
    @NotNull ItemUnit unit
  ) {
  }
}
