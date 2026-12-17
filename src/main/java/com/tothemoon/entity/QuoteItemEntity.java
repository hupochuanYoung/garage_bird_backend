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

/** Maps table `quote_item`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "quote_item")
public class QuoteItemEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id")
  private Long id;

  @Column(name = "garage_id", nullable = false, updatable = false)
  private Long garageId;

  @Column(name = "quote_id", nullable = false)
  private Long quoteId;

  @Column(name = "service_id")
  private Long serviceId;

  @Column(name = "description", nullable = false, length = 500)
  private String description;

  @Column(name = "quantity_hundredths", nullable = false)
  private Integer quantityHundredths = 100;

  @Enumerated(EnumType.STRING)
  @Column(name = "unit", nullable = false, length = 40)
  private ItemUnit unit = ItemUnit.JOB;

  @Column(name = "unit_price_cents", nullable = false)
  private Long unitPriceCents;

  @Column(name = "vat_rate_bp", nullable = false)
  private Integer vatRateBp;

  @Column(name = "sort_order", nullable = false)
  private Integer sortOrder = 0;

  @Override
  public boolean equals(Object o) {
    return this == o || (o instanceof QuoteItemEntity other && id != null && id.equals(other.id));
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
