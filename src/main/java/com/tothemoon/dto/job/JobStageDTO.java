package com.tothemoon.dto.job;

import com.tothemoon.enums.JobStage;
import jakarta.validation.constraints.NotNull;

public record JobStageDTO(
  @NotNull JobStage targetStage,
  String reason,
  String overCapacityReason,
  Boolean allowOverCapacity
) {
}
