package com.tothemoon.repository;

import com.tothemoon.entity.*;
import com.tothemoon.enums.*;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.QueryHint;

/**
 * Tenant-scoped repository. Extends the bare Repository marker (not JpaRepository) so that
 * unscoped findById / findAll / deleteById are not available by construction.
 */
public interface NotificationRepository extends Repository<NotificationEntity, Long> {

  <S extends NotificationEntity> S save(S entity);

  Optional<NotificationEntity> findByGarageIdAndId(Long garageId, Long id);

  boolean existsByGarageIdAndId(Long garageId, Long id);

  Page<NotificationEntity> findByGarageId(Long garageId, Pageable pageable);

  Optional<NotificationEntity> findByGarageIdAndDedupeKey(Long garageId, String dedupeKey);

  List<NotificationEntity> findByGarageIdAndJobIdAndStatus(Long garageId, Long jobId, NotificationStatus status);

  List<NotificationEntity> findByGarageIdAndStatusIn(Long garageId, Collection<NotificationStatus> statuses);

  long countByGarageIdAndStatusIn(Long garageId, Collection<NotificationStatus> statuses);

  /**
   * Cross-tenant worker queue (the one intended exception to tenant scoping).
   * Rows are locked with SKIP LOCKED so concurrent workers never claim the same notification.
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
  @Query("select n from NotificationEntity n where n.status = com.tothemoon.enums.NotificationStatus.SCHEDULED"
      + " and n.nextAttemptAt <= :now order by n.nextAttemptAt, n.id")
  List<NotificationEntity> claimDue(@Param("now") Instant now, Pageable pageable);

  /** Expired leases: must be reconciled with the provider, never blindly resent. */
  @Query("select n from NotificationEntity n where n.status = com.tothemoon.enums.NotificationStatus.PROCESSING"
      + " and n.processingUntil < :now order by n.id")
  List<NotificationEntity> findExpiredLeases(@Param("now") Instant now, Pageable pageable);
}
