package com.tothemoon.repository;

import com.tothemoon.entity.JobStatusChangeEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Tenant-scoped repository. Extends the bare Repository marker (not JpaRepository) so that
 * unscoped findById / findAll / deleteById are not available by construction.
 */
public interface JobStatusChangeRepository extends Repository<JobStatusChangeEntity, Long> {

  <S extends JobStatusChangeEntity> S save(S entity);

  Optional<JobStatusChangeEntity> findByGarageIdAndId(Long garageId, Long id);

  boolean existsByGarageIdAndId(Long garageId, Long id);

  Page<JobStatusChangeEntity> findByGarageId(Long garageId, Pageable pageable);

  List<JobStatusChangeEntity> findByGarageIdAndJobIdOrderByChangedAtAscIdAsc(Long garageId, Long jobId);
}
