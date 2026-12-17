package com.tothemoon.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

public record RequestDetailDTO(
    Long id,
    String requestNumber,
    RequestType type,
    RequestStatus status,
    String displayStatus,
    RequestSource source,
    Long customerId,
    Long vehicleId,
    CustomerSummaryDTO customer,
    VehicleSummaryDTO vehicle,
    List<RequestItemDTO> items,
    LocalDate preferredDate,
    BookingBucket preferredBucket,
    String customerNote,
    String internalNote,
    List<QuoteSummaryDTO> quotes,
    Instant createdAt) {}
