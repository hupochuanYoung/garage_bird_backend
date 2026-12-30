package com.tothemoon.dto.portal;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PublicQuoteReceiptDTO(
  boolean accepted,
  Instant submittedAt
) {
}
