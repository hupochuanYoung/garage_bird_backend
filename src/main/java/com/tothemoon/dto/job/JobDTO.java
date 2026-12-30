package com.tothemoon.dto.job;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tothemoon.dto.service.ServiceDTO.ServiceSnapshot;
import com.tothemoon.dto.common.PricingDTO;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.tothemoon.dto.common.ContactDTO;
import com.tothemoon.dto.common.VehicleIdentityDTO;
import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record JobDTO(
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long requestId,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long quoteId,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Integer quotedRevision,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long customerId,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long vehicleId,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) PricingDTO pricing,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long finalPriceCents,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String jobNumber,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String serviceSummary,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String currency,
  String customerNote,
  String internalNote,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) String cancellationReason,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) @Valid ContactDTO customer,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) @Valid VehicleIdentityDTO vehicle,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) JobStage stage,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) LocalDate scheduledDate,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) BookingBucket scheduledBucket,
  @PositiveOrZero Integer estimatedMinutes,
  @PositiveOrZero Integer odometerValue,
  OdometerUnit odometerUnit,
  @PositiveOrZero Long itemsVersion,
  @Valid List<JobItemDTO> items,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) @Valid List<JobStatusChangeDTO> timeline,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Boolean deleted,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) java.time.Instant deletedAt
) {
  /** A missing ID adds a line. A saved ID retains its server-side snapshots. */
  public record JobItemDTO(
    Long id,
    Long serviceId,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) ServiceSnapshot serviceSnapshot,
    @PositiveOrZero Long unitPriceCents,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long lineTotalCents,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long lineVatCents,
    String description,
    String note,
    JobItemType itemType,
    @Positive Integer quantityHundredths,
    @PositiveOrZero Integer vatRateBp,
    ItemUnit unit,
    JobItemStatus status,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) Boolean deleted,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) java.time.Instant deletedAt
  ) {
  }

  public record JobStatusChangeDTO(
    Long id,
    JobStage fromStage,
    JobStage toStage,
    Instant changedAt,
    String changedBy,
    String note
  ) {
  }
}
