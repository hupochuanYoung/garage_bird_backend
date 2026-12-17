package com.tothemoon.repository;

import com.tothemoon.entity.QuoteItemEntity;

import java.util.List;

public interface QuoteItemRepository extends TenantRepository<QuoteItemEntity> {

  List<QuoteItemEntity> findByGarageIdAndQuoteIdOrderBySortOrderAscIdAsc(Long garageId, Long quoteId);
}
