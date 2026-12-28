package com.tothemoon.entity;

import com.tothemoon.enums.JobStage;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Maps table `job_status_change`. Foreign keys are scalar ids; tenant integrity is enforced by composite FKs in the migration.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "job_status_change")
public class JobStatusChangeEntity {
  private String actorType;
  private String userId;
  @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON)
  @jakarta.persistence.Column(name = "user_snapshot_json", columnDefinition = "jsonb")
  private java.util.Map<String, Object> userSnapshotJson;


  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id")
  private Long id;

  @Column(name = "garage_id", nullable = false, updatable = false)
  private Long garageId;

  @Column(name = "job_id", nullable = false)
  private Long jobId;

  @Enumerated(EnumType.STRING)
  @Column(name = "from_stage", length = 40)
  private JobStage fromStage;

  @Enumerated(EnumType.STRING)
  @Column(name = "to_stage", nullable = false, length = 40)
  private JobStage toStage;

  @Column(name = "changed_by", nullable = false, length = 128)
  private String changedBy;

  @Column(name = "note", columnDefinition = "text")
  private String note;

  @Column(name = "changed_at", nullable = false)
  private Instant changedAt;

  @Override
  public boolean equals(Object o) {
    return this == o || (o instanceof JobStatusChangeEntity other && id != null && id.equals(other.id));
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
