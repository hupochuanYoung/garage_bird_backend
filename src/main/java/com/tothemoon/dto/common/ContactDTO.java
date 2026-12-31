package com.tothemoon.dto.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ContactDTO(
  @Size(max = 160) String name,
  @Size(max = 32) String phone,
  @Email @Size(max = 254) String email
) {
}
