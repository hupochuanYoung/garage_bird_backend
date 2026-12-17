package com.tothemoon.dto.request;

import com.tothemoon.enums.RequestAction;
import com.tothemoon.enums.RequestClosedReason;

public record RequestUpdateDTO(
  RequestAction action,
  RequestClosedReason closedReason,
  String internalNote
) {
}
