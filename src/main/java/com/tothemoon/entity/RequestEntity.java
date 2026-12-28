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
 * Maps table `request`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "request")
@org.hibernate.annotations.SQLRestriction("deleted_at is null")
public class RequestEntity {
  @jakarta.persistence.Column(name = "deleted_at")
  private java.time.Instant deletedAt;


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

  @Column(name = "request_number", nullable = false, length = 48)
  private String requestNumber;

  @Enumerated(EnumType.STRING)
  @Column(name = "type", nullable = false, length = 40)
  private RequestType type;

  @Enumerated(EnumType.STRING)
  @Column(name = "source", nullable = false, length = 40)
  private RequestSource source;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 40)
  private RequestStatus status = RequestStatus.PENDING;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "customer_snapshot_json", nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> customerSnapshotJson;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "vehicle_snapshot_json", nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> vehicleSnapshotJson;

  @Enumerated(EnumType.STRING)
  @Column(name = "contact_channel", length = 40)
  private ContactChannel contactChannel;

  @Column(name = "preferred_date")
  private LocalDate preferredDate;

  @Enumerated(EnumType.STRING)
  @Column(name = "preferred_bucket", length = 40)
  private BookingBucket preferredBucket;

  @Column(name = "customer_note", columnDefinition = "text")
  private String customerNote;

  @Column(name = "internal_note", columnDefinition = "text")
  private String internalNote;

  @Column(name = "closed_at")
  private Instant closedAt;

  @Enumerated(EnumType.STRING)
  @Column(name = "closed_reason", length = 40)
  private RequestClosedReason closedReason;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  public boolean isOpen() {
    return status != RequestStatus.CLOSED && status != RequestStatus.CONVERTED;
  }

  public void close(RequestClosedReason reason) {
    status = RequestStatus.CLOSED;
    closedReason = java.util.Objects.requireNonNull(reason);
    closedAt = Instant.now();
  }

  @Override
  public boolean equals(Object o) {
    return this == o || (o instanceof RequestEntity other && id != null && id.equals(other.id));
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
