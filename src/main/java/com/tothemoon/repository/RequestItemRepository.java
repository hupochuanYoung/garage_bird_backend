package com.tothemoon.repository;

import com.tothemoon.entity.RequestItemEntity;

import java.util.List;

public interface RequestItemRepository extends TenantRepository<RequestItemEntity> {

  List<RequestItemEntity> findByGarageIdAndRequestIdOrderBySortOrderAscIdAsc(Long garageId, Long requestId);
}
