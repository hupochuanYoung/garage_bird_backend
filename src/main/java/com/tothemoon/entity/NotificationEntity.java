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

/** Maps table `notification`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "notification")
public class NotificationEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id")
  private Long id;

  @Column(name = "garage_id", nullable = false, updatable = false)
  private Long garageId;

  @Column(name = "customer_id")
  private Long customerId;

  @Column(name = "vehicle_id")
  private Long vehicleId;

  @Column(name = "request_id")
  private Long requestId;

  @Column(name = "quote_id")
  private Long quoteId;

  @Column(name = "job_id")
  private Long jobId;

  @Enumerated(EnumType.STRING)
  @Column(name = "type", nullable = false, length = 40)
  private NotificationType type;

  @Enumerated(EnumType.STRING)
  @Column(name = "channel", nullable = false, length = 40)
  private NotificationChannel channel = NotificationChannel.SMS;

  @Column(name = "recipient", nullable = false, length = 254)
  private String recipient;

  @Column(name = "body", nullable = false, columnDefinition = "text")
  private String body;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 40)
  private NotificationStatus status = NotificationStatus.SCHEDULED;

  @Column(name = "dedupe_key", nullable = false, length = 255)
  private String dedupeKey;

  @Column(name = "scheduled_at", nullable = false)
  private Instant scheduledAt;

  @Column(name = "next_attempt_at")
  private Instant nextAttemptAt;

  @Column(name = "attempt_count", nullable = false)
  private Integer attemptCount = 0;

  @Column(name = "processing_until")
  private Instant processingUntil;

  @Column(name = "cancelled_at")
  private Instant cancelledAt;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Override
  public boolean equals(Object o) {
    return this == o || (o instanceof NotificationEntity other && id != null && id.equals(other.id));
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
