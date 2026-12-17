package com.tothemoon.dto.quote;

import com.tothemoon.enums.ContactChannel;
import com.tothemoon.enums.QuoteAction;
import jakarta.validation.constraints.NotNull;

public record QuoteActionDTO(
  @NotNull QuoteAction action,
  ContactChannel contactChannel,
  String reason,
  String note
) {
}
