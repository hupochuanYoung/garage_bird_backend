package com.tothemoon.dto.request;

import com.tothemoon.enums.RequestStatus;
import com.tothemoon.enums.RequestClosedReason;

public record RequestUpdateDTO(
  RequestStatus status,
  RequestClosedReason closedReason,
  String internalNote
) {
}
