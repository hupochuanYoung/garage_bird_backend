package com.tothemoon.repository;

import com.tothemoon.entity.GarageClosureEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Tenant-scoped repository. Extends the bare Repository marker (not JpaRepository) so that
 * unscoped findById / findAll / deleteById are not available by construction.
 */
public interface GarageClosureRepository extends Repository<GarageClosureEntity, Long> {

  <S extends GarageClosureEntity> S save(S entity);

  Optional<GarageClosureEntity> findByGarageIdAndId(Long garageId, Long id);

  boolean existsByGarageIdAndId(Long garageId, Long id);

  Page<GarageClosureEntity> findByGarageId(Long garageId, Pageable pageable);

  @Query("select c from GarageClosureEntity c where c.garageId = :garageId and c.startDate <= :to and c.endDate >= :from order by c.startDate, c.id")
  List<GarageClosureEntity> findOverlapping(@Param("garageId") Long garageId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
