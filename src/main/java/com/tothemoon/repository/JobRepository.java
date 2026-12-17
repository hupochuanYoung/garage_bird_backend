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
public interface JobRepository extends Repository<JobEntity, Long> {

  <S extends JobEntity> S save(S entity);

  Optional<JobEntity> findByGarageIdAndId(Long garageId, Long id);

  boolean existsByGarageIdAndId(Long garageId, Long id);

  Page<JobEntity> findByGarageId(Long garageId, Pageable pageable);

  Optional<JobEntity> findByGarageIdAndRequestId(Long garageId, Long requestId);

  Optional<JobEntity> findByGarageIdAndQuoteId(Long garageId, Long quoteId);

  Optional<JobEntity> findByGarageIdAndJobNumber(Long garageId, String jobNumber);

  Page<JobEntity> findByGarageIdAndVehicleId(Long garageId, Long vehicleId, Pageable pageable);

  Page<JobEntity> findByGarageIdAndCustomerId(Long garageId, Long customerId, Pageable pageable);

  Page<JobEntity> findByGarageIdAndScheduledDate(Long garageId, LocalDate scheduledDate, Pageable pageable);

  Page<JobEntity> findByGarageIdAndStage(Long garageId, JobStage stage, Pageable pageable);

  /** Confirmed jobs on the day that consume capacity (excludes the given stages, e.g. CANCELLED/NO_SHOW). */
  @Query("select count(j) from JobEntity j where j.garageId = :garageId and j.scheduledDate = :date and j.stage not in :excluded")
  long countCapacityUsed(@Param("garageId") Long garageId, @Param("date") LocalDate date, @Param("excluded") Collection<JobStage> excluded);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select j from JobEntity j where j.garageId = :garageId and j.id = :id")
  Optional<JobEntity> findForUpdate(@Param("garageId") Long garageId, @Param("id") Long id);
}
