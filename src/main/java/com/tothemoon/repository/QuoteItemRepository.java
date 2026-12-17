package com.tothemoon.repository;

import com.tothemoon.entity.QuoteItemEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Tenant-scoped repository. Extends the bare Repository marker (not JpaRepository) so that
 * unscoped findById / findAll / deleteById are not available by construction.
 */
public interface QuoteItemRepository extends Repository<QuoteItemEntity, Long> {

  <S extends QuoteItemEntity> S save(S entity);

  Optional<QuoteItemEntity> findByGarageIdAndId(Long garageId, Long id);

  boolean existsByGarageIdAndId(Long garageId, Long id);

  Page<QuoteItemEntity> findByGarageId(Long garageId, Pageable pageable);

  List<QuoteItemEntity> findByGarageIdAndQuoteIdOrderBySortOrderAscIdAsc(Long garageId, Long quoteId);
}
