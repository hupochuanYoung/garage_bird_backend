package com.tothemoon.repository;

import com.tothemoon.entity.GarageClosureEntity;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface GarageClosureRepository extends TenantRepository<GarageClosureEntity> {

  @Query("select c from GarageClosureEntity c where c.garageId = :garageId and c.startDate <= :to and c.endDate >= :from order by c.startDate, c.id")
  List<GarageClosureEntity> findOverlapping(@Param("garageId") Long garageId, @Param("from") LocalDate from, @Param("to") LocalDate to);

  boolean existsByGarageIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(Long garageId, LocalDate date, LocalDate sameDate);
}
