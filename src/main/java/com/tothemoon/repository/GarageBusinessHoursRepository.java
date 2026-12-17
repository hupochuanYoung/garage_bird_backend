package com.tothemoon.repository;

import com.tothemoon.entity.GarageBusinessHoursEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.util.Optional;

/**
 * Tenant-scoped repository. Extends the bare Repository marker (not JpaRepository) so that
 * unscoped findById / findAll / deleteById are not available by construction.
 */
public interface GarageBusinessHoursRepository extends Repository<GarageBusinessHoursEntity, Long> {

  <S extends GarageBusinessHoursEntity> S save(S entity);

  Optional<GarageBusinessHoursEntity> findByGarageIdAndId(Long garageId, Long id);

  boolean existsByGarageIdAndId(Long garageId, Long id);

  Page<GarageBusinessHoursEntity> findByGarageId(Long garageId, Pageable pageable);
}
