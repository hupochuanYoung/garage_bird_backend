package com.tothemoon.dto.job;

import com.fasterxml.jackson.annotation.JsonInclude;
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
  Long id,
  Long requestId,
  Long quoteId,
  Long customerId,
  Long vehicleId,
  Long estimatedTotalCents,
  Long finalPriceCents,
  Long pricedItemsTotalCents,
  String jobNumber,
  String serviceSummary,
  String currency,
  String customerNote,
  String internalNote,
  String cancellationReason,
  @Valid ContactDTO customer,
  @Valid VehicleIdentityDTO vehicle,
  JobStage stage,
  LocalDate scheduledDate,
  BookingBucket scheduledBucket,
  @PositiveOrZero Integer estimatedMinutes,
  @PositiveOrZero Integer odometerValue,
  OdometerUnit odometerUnit,
  HoldReason holdReason,
  boolean priceIncomplete,
  @Valid List<JobItemDTO> items,
  @Valid List<JobStatusChangeDTO> timeline
) {
  /**
   * Response item and PATCH /items request item.
   * On input: id targets an existing item (UPDATE/CANCEL); lineTotalCents and status are ignored.
   * operation is input-only and omitted from responses.
   */
  public record JobItemDTO(
    Long id,
    Long serviceId,
    @PositiveOrZero Long unitPriceCents,
    Long lineTotalCents,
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
