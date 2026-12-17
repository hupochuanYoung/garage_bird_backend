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
public interface JobItemRepository extends Repository<JobItemEntity, Long> {

  <S extends JobItemEntity> S save(S entity);

  Optional<JobItemEntity> findByGarageIdAndId(Long garageId, Long id);

  boolean existsByGarageIdAndId(Long garageId, Long id);

  Page<JobItemEntity> findByGarageId(Long garageId, Pageable pageable);

  List<JobItemEntity> findByGarageIdAndJobIdOrderBySortOrderAscIdAsc(Long garageId, Long jobId);

  List<JobItemEntity> findByGarageIdAndJobIdIn(Long garageId, Collection<Long> jobIds);
}
