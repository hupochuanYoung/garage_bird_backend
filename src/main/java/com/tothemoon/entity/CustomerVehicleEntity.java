package com.tothemoon.entity;

import com.tothemoon.enums.VehicleRelationship;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/**
 * Maps table `customer_vehicle`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "customer_vehicle")
public class CustomerVehicleEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id")
  private Long id;

  @Column(name = "garage_id", nullable = false, updatable = false)
  private Long garageId;

  @Column(name = "customer_id", nullable = false)
  private Long customerId;

  @Column(name = "vehicle_id", nullable = false)
  private Long vehicleId;

  @Enumerated(EnumType.STRING)
  @Column(name = "relationship", nullable = false, length = 40)
  private VehicleRelationship relationship = VehicleRelationship.UNKNOWN;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "ended_at")
  private Instant endedAt;

  @Override
  public boolean equals(Object o) {
    return this == o || (o instanceof CustomerVehicleEntity other && id != null && id.equals(other.id));
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
