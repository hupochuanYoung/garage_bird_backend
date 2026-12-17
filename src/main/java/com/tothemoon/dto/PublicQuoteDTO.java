package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record PublicQuoteDTO(
    String quoteNumber,
    Integer version,
    QuoteStatus status,
    String vehicleDisplay,
    List<PublicQuoteItemDTO> items,
    Long subtotalCents,
    Long vatTotalCents,
    Long totalCents,
    String currency,
    String customerNote,
    Instant validUntil) {}
