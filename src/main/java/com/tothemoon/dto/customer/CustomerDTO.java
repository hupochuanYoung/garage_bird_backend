package com.tothemoon.dto.customer;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tothemoon.enums.ContactChannel;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CustomerDTO(
  Long id,
  String name,
  String phone,
  String email,
  String internalNote,
  ContactChannel preferredContact,
  Instant archivedAt
) {
}
