package com.tothemoon.dto.request;

import com.tothemoon.dto.common.ContactDTO;
import com.tothemoon.dto.common.VehicleIdentityDTO;
import com.tothemoon.enums.BookingBucket;
import com.tothemoon.enums.ContactChannel;
import com.tothemoon.enums.RequestType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;
import java.util.List;

public record RequestInputDTO(
  @NotNull RequestType type,
  @NotNull @Valid ContactDTO customer,
  @NotNull @Valid VehicleIdentityDTO vehicle,
  @Valid List<RequestItemDTO> items,
  LocalDate preferredDate,
  BookingBucket preferredBucket,
  String customerNote,
  ContactChannel contactChannel
) {
  public record RequestItemDTO(
    Long serviceId,
    String description,
    String note,
    @Positive Integer quantityHundredths
  ) {
  }
}
