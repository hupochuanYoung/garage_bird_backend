package com.tothemoon.entity;

import com.tothemoon.enums.*;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

/** Maps table `sms_log`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "sms_log")
public class SmsLogEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id")
  private Long id;

  @Column(name = "garage_id", nullable = false, updatable = false)
  private Long garageId;

  @Column(name = "notification_id", nullable = false)
  private Long notificationId;

  @Column(name = "to_phone", nullable = false, length = 32)
  private String toPhone;

  @Column(name = "body", nullable = false, columnDefinition = "text")
  private String body;

  @Column(name = "segments")
  private Integer segments;

  @Column(name = "attempt_number", nullable = false)
  private Integer attemptNumber;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 40)
  private SmsStatus status = SmsStatus.QUEUED;

  @Column(name = "provider", nullable = false, length = 64)
  private String provider;

  @Column(name = "provider_message_id", length = 128)
  private String providerMessageId;

  @Column(name = "error_code", length = 64)
  private String errorCode;

  @Column(name = "error_message", columnDefinition = "text")
  private String errorMessage;

  @Column(name = "cost_micros")
  private Long costMicros;

  @Column(name = "currency", length = 3)
  private String currency;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "sent_at")
  private Instant sentAt;

  @Column(name = "delivered_at")
  private Instant deliveredAt;

  @Override
  public boolean equals(Object o) {
    return this == o || (o instanceof SmsLogEntity other && id != null && id.equals(other.id));
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
