package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record CustomerDetailDTO(
    Long id,
    String name,
    String phone,
    String email,
    ContactChannel preferredContact,
    Boolean serviceSmsEnabled,
    String internalNote,
    List<VehicleSummaryDTO> vehicles) {}
