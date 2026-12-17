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

/** Also used for contact snapshots: `id` is null when the contact was never matched to a profile. */
public record CustomerSummaryDTO(
    Long id, String name, String phone, String email, ContactChannel preferredContact) {}
