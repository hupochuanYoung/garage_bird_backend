package com.tothemoon.repository;

import com.tothemoon.entity.RequestItemEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Tenant-scoped repository. Extends the bare Repository marker (not JpaRepository) so that
 * unscoped findById / findAll / deleteById are not available by construction.
 */
public interface RequestItemRepository extends Repository<RequestItemEntity, Long> {

  <S extends RequestItemEntity> S save(S entity);

  Optional<RequestItemEntity> findByGarageIdAndId(Long garageId, Long id);

  boolean existsByGarageIdAndId(Long garageId, Long id);

  Page<RequestItemEntity> findByGarageId(Long garageId, Pageable pageable);

  List<RequestItemEntity> findByGarageIdAndRequestIdOrderBySortOrderAscIdAsc(Long garageId, Long requestId);
}
