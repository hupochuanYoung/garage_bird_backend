package com.tothemoon.repository;

import com.tothemoon.entity.GarageServiceEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Tenant-scoped repository. Extends the bare Repository marker (not JpaRepository) so that
 * unscoped findById / findAll / deleteById are not available by construction.
 */
public interface GarageServiceRepository extends Repository<GarageServiceEntity, Long> {

  <S extends GarageServiceEntity> S save(S entity);

  Optional<GarageServiceEntity> findByGarageIdAndId(Long garageId, Long id);

  boolean existsByGarageIdAndId(Long garageId, Long id);

  Page<GarageServiceEntity> findByGarageId(Long garageId, Pageable pageable);

  List<GarageServiceEntity> findByGarageIdAndActiveTrueOrderBySortOrderAscIdAsc(Long garageId);

  List<GarageServiceEntity> findByGarageIdAndActiveTrueAndVisibleOnlineTrueOrderBySortOrderAscIdAsc(Long garageId);
}
