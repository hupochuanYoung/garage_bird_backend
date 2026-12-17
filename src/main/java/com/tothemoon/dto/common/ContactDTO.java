package com.tothemoon.dto.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Email;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ContactDTO(
  String name,
  String phone,
  @Email String email
) {
}
