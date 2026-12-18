package com.tothemoon.dto.job;

import com.fasterxml.jackson.annotation.JsonInclude;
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
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long customerId,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long vehicleId,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long estimatedTotalCents,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long finalPriceCents,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long pricedItemsTotalCents,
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
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) @PositiveOrZero Integer odometerValue,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) OdometerUnit odometerUnit,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) HoldReason holdReason,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) boolean priceIncomplete,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) @Valid List<JobItemDTO> items,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) @Valid List<JobStatusChangeDTO> timeline
) {
  /**
   * Response item and PATCH /items request item.
   * On input: id targets an existing item (UPDATE/CANCEL); lineTotalCents is ignored and UPDATE can change status.
   * operation is input-only and omitted from responses.
   */
  public record JobItemDTO(
    Long id,
    Long serviceId,
    @PositiveOrZero Long unitPriceCents,
    @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long lineTotalCents,
    String description,
    String note,
    JobItemType itemType,
    @Positive Integer quantityHundredths,
    @PositiveOrZero Integer vatRateBp,
    ItemUnit unit,
    JobItemStatus status,
    @JsonInclude(JsonInclude.Include.NON_NULL) JobItemOperation operation
  ) {
  }

  public record JobStatusChangeDTO(
    JobStage fromStage,
    JobStage toStage,
    Instant changedAt,
    String changedBy,
    String note
  ) {
  }
}
