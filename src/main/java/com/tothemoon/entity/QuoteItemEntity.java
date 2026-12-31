package com.tothemoon.entity;

import com.tothemoon.enums.ItemUnit;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Maps table `quote_item`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "quote_item")
@org.hibernate.annotations.SQLRestriction("deleted_at is null")
public class QuoteItemEntity {
  @jakarta.persistence.Column(name = "deleted_at")
  private java.time.Instant deletedAt;
  @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
  @Column(name = "service_snapshot", columnDefinition = "jsonb", nullable = false, updatable = false)
  private java.util.Map<String, Object> serviceSnapshot;

  public void capture(GarageServiceEntity service) {
    serviceSnapshot = service.snapshot();
  }


  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id")
  private Long id;

  @Column(name = "garage_id", nullable = false, updatable = false)
  private Long garageId;

  @Column(name = "quote_id", nullable = false, updatable = false)
  private Long quoteId;

  @Column(name = "service_id", nullable = false, updatable = false)
  private Long serviceId;

  @Column(name = "description", nullable = false, updatable = false, length = 500)
  private String description;

  @Column(name = "quantity_hundredths", nullable = false, updatable = false)
  private Integer quantityHundredths = 100;

  @Enumerated(EnumType.STRING)
  @Column(name = "unit", nullable = false, updatable = false, length = 40)
  private ItemUnit unit = ItemUnit.JOB;

  @Column(name = "unit_price_cents", nullable = false)
  private Long unitPriceCents;

  @Column(name = "vat_rate_bp", nullable = false, updatable = false)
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
