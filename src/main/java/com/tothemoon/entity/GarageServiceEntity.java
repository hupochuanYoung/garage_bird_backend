package com.tothemoon.entity;

import com.tothemoon.enums.ItemUnit;
import com.tothemoon.enums.PricingType;
import com.tothemoon.enums.ServiceCategory;
import com.tothemoon.enums.ServiceOrigin;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/**
 * Maps table `garage_service`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "garage_service")
@org.hibernate.annotations.SQLRestriction("deleted_at is null")
public class GarageServiceEntity {
  @jakarta.persistence.Column(name = "deleted_at")
  private java.time.Instant deletedAt;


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

  /** Freeze only the catalog attributes shared by all three types of line. */
  public java.util.Map<String, Object> snapshot() {
    var values = new java.util.LinkedHashMap<String, Object>();
    values.put("schema_version", 1);
    values.put("snapshot_at", Instant.now().toString());
    values.put("name", name);
    values.put("category", category.name());
    values.put("pricing_type", pricingType.name());
    values.put("estimated_minutes", estimatedMinutes);
    values.put("id", id);
    values.put("description", description);
    values.put("origin", origin.name());
    values.put("default_price_cents", defaultPriceCents);
    values.put("default_vat_rate_bp", defaultVatRateBp);
    values.put("unit", unit.name());
    values.put("sort_order", sortOrder);
    values.put("active", active);
    values.put("visible_online", visibleOnline);
    values.put("bookable_online", bookableOnline);
    return values;
  }

  @Override
  public boolean equals(Object o) {
    return this == o || (o instanceof GarageServiceEntity other && id != null && id.equals(other.id));
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
