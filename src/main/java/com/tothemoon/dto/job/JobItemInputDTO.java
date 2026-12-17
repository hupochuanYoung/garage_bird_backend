package com.tothemoon.dto.job;

import com.tothemoon.enums.ItemUnit;
import com.tothemoon.enums.JobItemOperation;
import com.tothemoon.enums.JobItemStatus;
import com.tothemoon.enums.JobItemType;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

public record JobItemInputDTO(
  Long itemId,
  Long serviceId,
  @PositiveOrZero Long unitPriceCents,
  JobItemOperation operation,
  String description,
  String note,
  JobItemType itemType,
  @Positive Integer quantityHundredths,
  @PositiveOrZero Integer vatRateBp,
  ItemUnit unit,
  JobItemStatus status
) {
}
