package com.tothemoon.entity;

import com.tothemoon.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

/**
 * Maps table `job`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "job")
@org.hibernate.annotations.SQLRestriction("deleted_at is null")
public class JobEntity {
  @jakarta.persistence.Column(name = "deleted_at")
  private java.time.Instant deletedAt;
  @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
  @jakarta.persistence.Column(name = "garage_snapshot_json", columnDefinition = "jsonb")
  private java.util.Map<String, Object> garageSnapshotJson;
  private Long subtotalCents;
  private Long vatTotalCents;


  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id")
  private Long id;

  @Column(name = "garage_id", nullable = false, updatable = false)
  private Long garageId;

  @Column(name = "customer_id", nullable = false)
  private Long customerId;

  @Column(name = "vehicle_id", nullable = false)
  private Long vehicleId;

  @Column(name = "request_id")
  private Long requestId;

  @Column(name = "quote_id")
  private Long quoteId;
  private Integer quotedRevision;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "customer_snapshot_json", nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> customerSnapshotJson;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "vehicle_snapshot_json", nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> vehicleSnapshotJson;

  @Column(name = "job_number", nullable = false, length = 48)
  private String jobNumber;

  @Enumerated(EnumType.STRING)
  @Column(name = "source", nullable = false, length = 40)
  private RequestSource source;

  @Enumerated(EnumType.STRING)
  @Column(name = "stage", nullable = false, length = 40)
  private JobStage stage;

  @Column(name = "scheduled_date")
  private LocalDate scheduledDate;

  @Enumerated(EnumType.STRING)
  @Column(name = "scheduled_bucket", length = 40)
  private BookingBucket scheduledBucket;

  @Column(name = "estimated_minutes")
  private Integer estimatedMinutes;

  @Column(name = "odometer_value")
  private Integer odometerValue;

  @Enumerated(EnumType.STRING)
  @Column(name = "odometer_unit", length = 40)
  private OdometerUnit odometerUnit;

  @Column(name = "currency", nullable = false, length = 3)
  private String currency;

  @Column(name = "items_version", nullable = false)
  private long itemsVersion;

  @Column(name = "final_price_cents")
  private Long finalPriceCents;

  @Column(name = "customer_note", columnDefinition = "text")
  private String customerNote;

  @Column(name = "internal_note", columnDefinition = "text")
  private String internalNote;

  @Column(name = "cancellation_reason", length = 255)
  private String cancellationReason;

  @Column(name = "idempotency_key", length = 128, updatable = false)
  private String idempotencyKey;

  @Column(name = "creation_fingerprint", length = 64, updatable = false)
  private String creationFingerprint;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Override
  public boolean equals(Object o) {
    return this == o || (o instanceof JobEntity other && id != null && id.equals(other.id));
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
