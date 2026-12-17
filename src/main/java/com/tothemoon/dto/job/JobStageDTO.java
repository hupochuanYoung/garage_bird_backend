package com.tothemoon.dto.job;

import com.tothemoon.enums.HoldReason;
import com.tothemoon.enums.JobStage;
import com.tothemoon.enums.OdometerUnit;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record JobStageDTO(
  @NotNull JobStage targetStage,
  HoldReason holdReason,
  String reason,
  String overCapacityReason,
  @PositiveOrZero Integer odometerValue,
  OdometerUnit odometerUnit,
  Boolean allowOverCapacity
) {
}
