package com.tothemoon.repository;

import com.tothemoon.entity.GarageBusinessHoursEntity;

import java.util.List;

public interface GarageBusinessHoursRepository extends TenantRepository<GarageBusinessHoursEntity> {

  List<GarageBusinessHoursEntity> findByGarageIdOrderByDayOfWeekAscOpenTimeAscIdAsc(Long garageId);
}
