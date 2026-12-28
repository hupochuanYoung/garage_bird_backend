package com.tothemoon.entity;

import com.tothemoon.enums.ItemUnit;
import com.tothemoon.enums.JobItemStatus;
import com.tothemoon.enums.JobItemType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/**
 * Maps table `job_item`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "job_item")
@org.hibernate.annotations.SQLRestriction("deleted_at is null")
public class JobItemEntity {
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

  @Column(name = "job_id", nullable = false)
  private Long jobId;

  @Column(name = "service_id")
  private Long serviceId;

  @Column(name = "quote_item_id")
  private Long quoteItemId;

  @Column(name = "description", nullable = false, length = 500)
  private String description;

  @Enumerated(EnumType.STRING)
  @Column(name = "item_type", nullable = false, length = 40)
  private JobItemType itemType = JobItemType.SERVICE;

  @Column(name = "quantity_hundredths", nullable = false)
  private Integer quantityHundredths = 100;

  @Enumerated(EnumType.STRING)
  @Column(name = "unit", nullable = false, length = 40)
  private ItemUnit unit = ItemUnit.JOB;

  @Column(name = "unit_price_cents")
  private Long unitPriceCents;

  @Column(name = "vat_rate_bp")
  private Integer vatRateBp;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 40)
  private JobItemStatus status = JobItemStatus.PENDING;

  @Column(name = "note", columnDefinition = "text")
  private String note;

  @Column(name = "sort_order", nullable = false)
  private Integer sortOrder = 0;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Override
  public boolean equals(Object o) {
    return this == o || (o instanceof JobItemEntity other && id != null && id.equals(other.id));
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
