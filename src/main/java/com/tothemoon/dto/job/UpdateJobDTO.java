package com.tothemoon.dto.job;

import jakarta.validation.constraints.PositiveOrZero;

public record UpdateJobDTO(
  @PositiveOrZero Integer estimatedMinutes,
  String customerNote,
  String internalNote
) {
}
