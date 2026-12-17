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
public interface RequestRepository extends Repository<RequestEntity, Long> {

  <S extends RequestEntity> S save(S entity);

  Optional<RequestEntity> findByGarageIdAndId(Long garageId, Long id);

  boolean existsByGarageIdAndId(Long garageId, Long id);

  Page<RequestEntity> findByGarageId(Long garageId, Pageable pageable);

  Optional<RequestEntity> findByGarageIdAndRequestNumber(Long garageId, String requestNumber);

  Page<RequestEntity> findByGarageIdAndStatus(Long garageId, RequestStatus status, Pageable pageable);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from RequestEntity r where r.garageId = :garageId and r.id = :id")
  Optional<RequestEntity> findForUpdate(@Param("garageId") Long garageId, @Param("id") Long id);
}
