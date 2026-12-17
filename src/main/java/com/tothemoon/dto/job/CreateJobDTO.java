package com.tothemoon.dto.job;

import com.tothemoon.dto.customer.CustomerInputDTO;
import com.tothemoon.dto.vehicle.VehicleInputDTO;
import com.tothemoon.enums.BookingBucket;
import com.tothemoon.enums.JobCreateMode;
import com.tothemoon.enums.OdometerUnit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.LocalDate;
import java.util.List;

public record CreateJobDTO(
  @NotNull JobCreateMode mode,
  Long requestId,
  Long acceptedQuoteId,
  Long customerId,
  Long vehicleId,
  @Valid CustomerInputDTO newCustomer,
  @Valid VehicleInputDTO newVehicle,
  LocalDate scheduledDate,
  BookingBucket scheduledBucket,
  @Valid List<JobItemInputDTO> items,
  @PositiveOrZero Integer estimatedMinutes,
  @PositiveOrZero Integer odometerValue,
  OdometerUnit odometerUnit,
  String customerNote,
  String internalNote,
  String overCapacityReason,
  Boolean allowOverCapacity
) {
}
