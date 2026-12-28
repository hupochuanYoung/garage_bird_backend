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
  private String serviceName;
  private String serviceCategory;
  private String pricingType;
  private Integer estimatedMinutes;

  public void capture(GarageServiceEntity service) {
    serviceName = service.getName();
    serviceCategory = service.getCategory().name();
    pricingType = service.getPricingType().name();
    estimatedMinutes = service.getEstimatedMinutes();
  }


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
