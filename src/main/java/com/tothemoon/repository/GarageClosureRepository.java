package com.tothemoon.repository;

import com.tothemoon.entity.GarageClosureEntity;

import java.time.LocalDate;
import java.util.List;

public interface GarageClosureRepository extends TenantRepository<GarageClosureEntity> {

  List<GarageClosureEntity> findByGarageIdOrderByStartDateAscEndDateAscIdAsc(Long garageId);

  boolean existsByGarageIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(Long garageId, LocalDate date, LocalDate sameDate);
}
