package com.tothemoon.repository;

import com.tothemoon.entity.*;
import com.tothemoon.enums.*;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.QueryHint;

/**
 * Tenant-scoped repository. Extends the bare Repository marker (not JpaRepository) so that
 * unscoped findById / findAll / deleteById are not available by construction.
 */
public interface VehicleRepository extends Repository<VehicleEntity, Long> {

  <S extends VehicleEntity> S save(S entity);

  Optional<VehicleEntity> findByGarageIdAndId(Long garageId, Long id);

  boolean existsByGarageIdAndId(Long garageId, Long id);

  Page<VehicleEntity> findByGarageId(Long garageId, Pageable pageable);

  Optional<VehicleEntity> findByGarageIdAndRegCountryAndRegNumberNormalized(Long garageId, String regCountry, String regNumberNormalized);

  Optional<VehicleEntity> findByGarageIdAndVin(Long garageId, String vin);

  @Query("select v from VehicleEntity v where v.garageId = :garageId"
      + " and (:q is null or v.regNumberNormalized like concat('%', cast(:q as string), '%')"
      + " or v.vin like concat('%', cast(:q as string), '%')"
      + " or lower(v.make) like lower(concat('%', cast(:q as string), '%'))"
      + " or lower(v.model) like lower(concat('%', cast(:q as string), '%')))")
  Page<VehicleEntity> search(@Param("garageId") Long garageId, @Param("q") String q, Pageable pageable);
}
