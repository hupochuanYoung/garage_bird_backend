package com.tothemoon.dto.customer;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.tothemoon.enums.ContactChannel;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/**
 * Used as both response and create/update request body.
 * Deletion is server-managed.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CustomerDTO(
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
  @Size(max = 160) String name,
  @Size(max = 32) String phone,
  @Email @Size(max = 254) String email,
  String internalNote,
  ContactChannel preferredContact,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Boolean deleted,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Instant deletedAt
) {
}
