package com.tothemoon.dto;

import com.tothemoon.enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record CustomerInputDTO(
    @Size(max = 160) String name,
    @Size(max = 32) String phone,
    @Email @Size(max = 254) String email,
    ContactChannel preferredContact,
    Boolean serviceSmsEnabled,
    String internalNote) {}
