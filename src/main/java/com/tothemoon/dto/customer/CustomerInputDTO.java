package com.tothemoon.dto.customer;

import com.tothemoon.enums.ContactChannel;
import jakarta.validation.constraints.Email;

public record CustomerInputDTO(
  String name,
  String phone,
  @Email String email,
  String internalNote,
  ContactChannel preferredContact,
  Boolean archived
) {
}
