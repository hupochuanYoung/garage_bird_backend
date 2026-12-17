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

public record QuoteDetailDTO(
    @JsonUnwrapped QuoteSummaryDTO summary,
    List<QuoteItemDTO> items,
    Long subtotalCents,
    Long vatTotalCents,
    String customerNote,
    Instant sentAt,
    Instant acceptedAt,
    Instant declinedAt) {}
