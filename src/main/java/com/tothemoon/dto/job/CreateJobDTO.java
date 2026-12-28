package com.tothemoon.dto.job;

import com.tothemoon.dto.common.ContactDTO;
import com.tothemoon.dto.customer.CustomerDTO;
import com.tothemoon.dto.job.JobDTO.JobItemDTO;
import com.tothemoon.dto.vehicle.VehicleDTO;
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
  @Valid CustomerDTO newCustomer,
  Boolean confirmNewCustomer,
  @Valid VehicleDTO newVehicle,
  Boolean linkVehicle,
  com.tothemoon.enums.VehicleRelationship relationship,
  @Valid ContactDTO customerChanges,
  LocalDate scheduledDate,
  BookingBucket scheduledBucket,
  @Valid List<@NotNull JobItemDTO> items,
  @PositiveOrZero Integer estimatedMinutes,
  @PositiveOrZero Integer odometerValue,
  OdometerUnit odometerUnit,
  String customerNote,
  String internalNote,
  String overCapacityReason,
  Boolean allowOverCapacity
) {
}
