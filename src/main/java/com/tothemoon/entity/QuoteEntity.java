package com.tothemoon.entity;

import com.tothemoon.enums.*;
import java.time.LocalDate;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/**
 * Maps table `quote`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "quote")
@org.hibernate.annotations.SQLRestriction("deleted_at is null")
public class QuoteEntity {
  @jakarta.persistence.Column(name = "deleted_at")
  private java.time.Instant deletedAt;
  @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
  @jakarta.persistence.Column(name = "garage_snapshot", columnDefinition = "jsonb", nullable = false, updatable = false)
  private java.util.Map<String, Object> garageSnapshot;
  @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
  @jakarta.persistence.Column(name = "customer_snapshot", columnDefinition = "jsonb", nullable = false, updatable = false)
  private java.util.Map<String, Object> customerSnapshot;
  @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
  @jakarta.persistence.Column(name = "vehicle_snapshot", columnDefinition = "jsonb", nullable = false, updatable = false)
  private java.util.Map<String, Object> vehicleSnapshot;
  private java.time.Instant firstPublishedAt;
  private int revision = 0;


  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id")
  private Long id;

  @Column(name = "garage_id", nullable = false, updatable = false)
  private Long garageId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, updatable = false)
  private QuoteType type;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, updatable = false)
  private IntakeSource source;

  @Enumerated(EnumType.STRING)
  private ContactChannel contactChannel;
  private LocalDate preferredDate;
  @Enumerated(EnumType.STRING)
  private BookingBucket preferredBucket;
  private String internalNote;
  private String quoteNote;
  private Instant closedAt;
  @Enumerated(EnumType.STRING)
  private QuoteClosedReason closedReason;

  @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private java.util.Map<String, Object> intakeSnapshot;

  @Column(name = "quote_number", nullable = false, length = 48)
  private String quoteNumber;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 40)
  private QuoteStatus status = QuoteStatus.DRAFT;

  @Column(name = "currency", nullable = false, length = 3)
  private String currency;

  @Column(name = "subtotal_cents", nullable = false)
  private Long subtotalCents = 0L;

  @Column(name = "vat_total_cents", nullable = false)
  private Long vatTotalCents = 0L;

  @Column(name = "total_cents", nullable = false)
  private Long totalCents = 0L;

  @Column(name = "customer_note", columnDefinition = "text")
  private String customerNote;

  @Column(name = "valid_until")
  private Instant validUntil;

  @Column(name = "published_at")
  private Instant publishedAt;

  @Column(name = "accepted_at")
  private Instant acceptedAt;

  @Column(name = "declined_at")
  private Instant declinedAt;

  @Column(name = "public_token_hash", length = 128)
  private String publicTokenHash;

  @Column(name = "public_token_expires_at")
  private Instant publicTokenExpiresAt;

  @Column(name = "decision_actor", length = 128)
  private String decisionActor;

  @Enumerated(EnumType.STRING)
  @Column(name = "decision_channel", length = 40)
  private ContactChannel decisionChannel;

  @Column(name = "decision_note", columnDefinition = "text")
  private String decisionNote;

  @Column(name = "cancellation_reason", length = 255)
  private String cancellationReason;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  public QuoteStatus effectiveStatus() {
    return status == QuoteStatus.PUBLISHED && validUntil != null && !validUntil.isAfter(Instant.now())
      ? QuoteStatus.EXPIRED : status;
  }

  /** Editing invalidates both the old link and the decision about the previous price. */
  public void resetDraft() {
    status = QuoteStatus.DRAFT;
    publicTokenHash = null;
    publicTokenExpiresAt = null;
    publishedAt = null;
    acceptedAt = null;
    declinedAt = null;
    decisionActor = null;
    decisionChannel = null;
    decisionNote = null;
    cancellationReason = null;
  }

  public void cancel(String reason) {
    status = QuoteStatus.CANCELLED;
    cancellationReason = reason;
    publicTokenHash = null;
    publicTokenExpiresAt = null;
  }

  @Override
  public boolean equals(Object o) {
    return this == o || (o instanceof QuoteEntity other && id != null && id.equals(other.id));
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
