package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record UpdateJobStageDTO(
    @NotNull JobStage targetStage,
    HoldReason holdReason,
    String reason,
    @Min(0) Integer odometerValue,
    OdometerUnit odometerUnit) {}
