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

/** Maps table `garage`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "garage")
public class GarageEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id")
  private Long id;

  @Column(name = "name", nullable = false, length = 160)
  private String name;

  @Column(name = "phone", length = 32)
  private String phone;

  @Column(name = "email", length = 254)
  private String email;

  @Column(name = "address_line1", length = 200)
  private String addressLine1;

  @Column(name = "address_line2", length = 200)
  private String addressLine2;

  @Column(name = "city", length = 100)
  private String city;

  @Column(name = "county", length = 100)
  private String county;

  @Column(name = "eircode", length = 16)
  private String eircode;

  @Column(name = "latitude", precision = 9, scale = 6)
  private BigDecimal latitude;

  @Column(name = "longitude", precision = 9, scale = 6)
  private BigDecimal longitude;

  @Column(name = "timezone", nullable = false, length = 64)
  private String timezone = "Europe/Dublin";

  @Column(name = "currency", nullable = false, length = 3)
  private String currency = "EUR";

  @Column(name = "sms_sender", length = 64)
  private String smsSender;

  @Column(name = "max_daily_capacity", nullable = false)
  private Integer maxDailyCapacity = 6;

  @Column(name = "lead_time_hours", nullable = false)
  private Integer leadTimeHours = 2;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "notification_settings_json", nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> notificationSettingsJson = new HashMap<>();

  @Column(name = "is_active", nullable = false)
  private Boolean active = true;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Override
  public boolean equals(Object o) {
    return this == o || (o instanceof GarageEntity other && id != null && id.equals(other.id));
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
