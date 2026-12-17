package com.tothemoon.dto.customer;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tothemoon.enums.ContactChannel;
import jakarta.validation.constraints.Email;

import java.time.Instant;

/**
 * Used as both response and create/update request body.
 * On input, id is ignored; archivedAt non-null archives (server sets the timestamp), null un-archives.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CustomerDTO(
  Long id,
  String name,
  String phone,
  @Email String email,
  String internalNote,
  ContactChannel preferredContact,
  Instant archivedAt
) {
}
