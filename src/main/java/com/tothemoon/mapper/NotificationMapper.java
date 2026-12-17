package com.tothemoon.mapper;

import com.tothemoon.dto.NotificationSummaryDTO;
import com.tothemoon.dto.SmsLogDTO;
import com.tothemoon.entity.NotificationEntity;
import com.tothemoon.entity.SmsLogEntity;
import com.tothemoon.enums.SmsStatus;
import com.tothemoon.util.TextUtils;
import org.springframework.stereotype.Component;

/** Never returns the message body, full recipient, provider message id or cost. */
@Component
public class NotificationMapper {

  public NotificationSummaryDTO toSummary(NotificationEntity n, SmsStatus latestDeliveryStatus) {
    return new NotificationSummaryDTO(
        n.getId(),
        n.getType(),
        n.getChannel(),
        TextUtils.mask(n.getRecipient()),
        n.getStatus(),
        n.getScheduledAt(),
        n.getAttemptCount(),
        latestDeliveryStatus);
  }

  public SmsLogDTO toSmsLogDto(SmsLogEntity l) {
    return new SmsLogDTO(
        l.getId(), l.getAttemptNumber(), l.getStatus(), l.getSentAt(), l.getDeliveredAt(), l.getErrorCode());
  }
}
