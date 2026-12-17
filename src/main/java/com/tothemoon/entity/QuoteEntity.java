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

/** Maps table `quote`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "quote")
public class QuoteEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id")
  private Long id;

  @Column(name = "garage_id", nullable = false, updatable = false)
  private Long garageId;

  @Column(name = "request_id", nullable = false)
  private Long requestId;

  @Column(name = "quote_number", nullable = false, length = 48)
  private String quoteNumber;

  @Column(name = "version", nullable = false)
  private Integer version = 1;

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

  @Column(name = "sent_at")
  private Instant sentAt;

  @Column(name = "accepted_at")
  private Instant acceptedAt;

  @Column(name = "declined_at")
  private Instant declinedAt;

  @Column(name = "public_token_hash", length = 128)
  private String publicTokenHash;

  @Column(name = "public_token_expires_at")
  private Instant publicTokenExpiresAt;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Override
  public boolean equals(Object o) {
    return this == o || (o instanceof QuoteEntity other && id != null && id.equals(other.id));
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
