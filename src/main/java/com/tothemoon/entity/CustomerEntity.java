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

/** Maps table `customer`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "customer")
public class CustomerEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id")
  private Long id;

  @Column(name = "garage_id", nullable = false, updatable = false)
  private Long garageId;

  @Column(name = "name", length = 160)
  private String name;

  @Column(name = "phone", length = 32)
  private String phone;

  @Column(name = "email", length = 254)
  private String email;

  @Enumerated(EnumType.STRING)
  @Column(name = "preferred_contact", length = 40)
  private ContactChannel preferredContact;

  @Column(name = "phone_verified_at")
  private Instant phoneVerifiedAt;

  @Column(name = "service_sms_enabled", nullable = false)
  private Boolean serviceSmsEnabled = false;

  @Column(name = "marketing_sms_consent", nullable = false)
  private Boolean marketingSmsConsent = false;

  @Column(name = "marketing_consent_at")
  private Instant marketingConsentAt;

  @Column(name = "marketing_consent_revoked_at")
  private Instant marketingConsentRevokedAt;

  @Column(name = "marketing_consent_source", length = 160)
  private String marketingConsentSource;

  @Column(name = "internal_note", columnDefinition = "text")
  private String internalNote;

  @Column(name = "archived_at")
  private Instant archivedAt;

  @CreationTimestamp
  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Override
  public boolean equals(Object o) {
    return this == o || (o instanceof CustomerEntity other && id != null && id.equals(other.id));
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
