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

/** Maps table `vehicle`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "vehicle")
public class VehicleEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id")
  private Long id;

  @Column(name = "garage_id", nullable = false, updatable = false)
  private Long garageId;

  @Column(name = "reg_number", length = 32)
  private String regNumber;

  @Column(name = "reg_number_normalized", length = 32)
  private String regNumberNormalized;

  @Column(name = "reg_country", nullable = false, length = 2)
  private String regCountry = "IE";

  @Column(name = "vin", length = 17)
  private String vin;

  @Column(name = "make", length = 80)
  private String make;

  @Column(name = "model", length = 80)
  private String model;

  @Column(name = "variant", length = 80)
  private String variant;

  @Column(name = "year")
  private Integer year;

  @Enumerated(EnumType.STRING)
  @Column(name = "fuel_type", length = 40)
  private FuelType fuelType;

  @Column(name = "engine_size_cc")
  private Integer engineSizeCc;

  @Enumerated(EnumType.STRING)
  @Column(name = "transmission", length = 40)
  private Transmission transmission;

  @Column(name = "color", length = 50)
  private String color;

  @Column(name = "last_odometer_value")
  private Integer lastOdometerValue;

  @Enumerated(EnumType.STRING)
  @Column(name = "last_odometer_unit", length = 40)
  private OdometerUnit lastOdometerUnit;

  @Column(name = "nct_due_date")
  private LocalDate nctDueDate;

  @Column(name = "last_service_date")
  private LocalDate lastServiceDate;

  @Column(name = "internal_note", columnDefinition = "text")
  private String internalNote;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Override
  public boolean equals(Object o) {
    return this == o || (o instanceof VehicleEntity other && id != null && id.equals(other.id));
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
