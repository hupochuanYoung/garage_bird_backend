package com.tothemoon.repository;

import com.tothemoon.entity.JobStatusChangeEntity;

import java.util.List;

public interface JobStatusChangeRepository extends TenantRepository<JobStatusChangeEntity> {

  List<JobStatusChangeEntity> findByGarageIdAndJobIdOrderByChangedAtAscIdAsc(Long garageId, Long jobId);
}
