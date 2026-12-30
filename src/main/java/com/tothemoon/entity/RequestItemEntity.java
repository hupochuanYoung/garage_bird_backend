package com.tothemoon.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Maps table `request_item`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "request_item")
@org.hibernate.annotations.SQLRestriction("deleted_at is null")
public class RequestItemEntity {
  @jakarta.persistence.Column(name = "deleted_at")
  private java.time.Instant deletedAt;
  @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
  @Column(name = "service_snapshot", columnDefinition = "jsonb", updatable = false)
  private java.util.Map<String, Object> serviceSnapshot;
  @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
  private com.tothemoon.enums.ItemUnit unit;

  public void capture(GarageServiceEntity service) {
    serviceSnapshot = service.snapshot();
    unit = service.getUnit();
  }


  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id")
  private Long id;

  @Column(name = "garage_id", nullable = false, updatable = false)
  private Long garageId;

  @Column(name = "request_id", nullable = false)
  private Long requestId;

  @Column(name = "service_id")
  private Long serviceId;

  @Column(name = "description", nullable = false, length = 500)
  private String description;

  @Column(name = "quantity_hundredths", nullable = false)
  private Integer quantityHundredths = 100;

  @Column(name = "note", columnDefinition = "text")
  private String note;

  @Column(name = "sort_order", nullable = false)
  private Integer sortOrder = 0;

  @Override
  public boolean equals(Object o) {
    return this == o || (o instanceof RequestItemEntity other && id != null && id.equals(other.id));
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
