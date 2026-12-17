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

/** Maps table `garage_service`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "garage_service")
public class GarageServiceEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id")
  private Long id;

  @Column(name = "garage_id", nullable = false, updatable = false)
  private Long garageId;

  @Column(name = "name", nullable = false, length = 160)
  private String name;

  @Column(name = "description", columnDefinition = "text")
  private String description;

  @Enumerated(EnumType.STRING)
  @Column(name = "category", nullable = false, length = 40)
  private ServiceCategory category = ServiceCategory.OTHER;

  @Enumerated(EnumType.STRING)
  @Column(name = "origin", nullable = false, length = 40)
  private ServiceOrigin origin = ServiceOrigin.GARAGE_CUSTOM;

  @Enumerated(EnumType.STRING)
  @Column(name = "pricing_type", nullable = false, length = 40)
  private PricingType pricingType = PricingType.QUOTE_REQUIRED;

  @Column(name = "default_price_cents")
  private Long defaultPriceCents;

  @Column(name = "default_vat_rate_bp")
  private Integer defaultVatRateBp;

  @Enumerated(EnumType.STRING)
  @Column(name = "unit", nullable = false, length = 40)
  private ItemUnit unit = ItemUnit.JOB;

  @Column(name = "estimated_minutes")
  private Integer estimatedMinutes;

  @Column(name = "is_active", nullable = false)
  private Boolean active = true;

  @Column(name = "is_visible_online", nullable = false)
  private Boolean visibleOnline = false;

  @Column(name = "is_bookable_online", nullable = false)
  private Boolean bookableOnline = false;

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
    return this == o || (o instanceof GarageServiceEntity other && id != null && id.equals(other.id));
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
