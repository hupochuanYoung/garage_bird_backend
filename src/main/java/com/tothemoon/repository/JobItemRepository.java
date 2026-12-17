package com.tothemoon.repository;

import com.tothemoon.entity.JobItemEntity;

import java.util.Collection;
import java.util.List;

public interface JobItemRepository extends TenantRepository<JobItemEntity> {

  List<JobItemEntity> findByGarageIdAndJobIdOrderBySortOrderAscIdAsc(Long garageId, Long jobId);

  List<JobItemEntity> findByGarageIdAndJobIdInOrderBySortOrderAscIdAsc(Long garageId, Collection<Long> jobIds);
}
