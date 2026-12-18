package com.tothemoon.dto.customer;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.tothemoon.enums.ContactChannel;
import jakarta.validation.constraints.Email;

import java.time.Instant;

/**
 * Used as both response and create/update request body.
 * Only the archived flag changes archive state. The server owns the timestamp.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CustomerDTO(
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Long id,
  String name,
  String phone,
  @Email String email,
  String internalNote,
  ContactChannel preferredContact,
  Boolean archived,
  @JsonProperty(access = JsonProperty.Access.READ_ONLY) Instant archivedAt
) {
}
