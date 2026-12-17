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
public interface CustomerRepository extends Repository<CustomerEntity, Long> {

  <S extends CustomerEntity> S save(S entity);

  Optional<CustomerEntity> findByGarageIdAndId(Long garageId, Long id);

  boolean existsByGarageIdAndId(Long garageId, Long id);

  Page<CustomerEntity> findByGarageId(Long garageId, Pageable pageable);

  /** Shared phones are expected: callers must present all candidates, never auto-merge. */
  List<CustomerEntity> findByGarageIdAndPhoneAndArchivedAtIsNull(Long garageId, String phone);

  @Query("select c from CustomerEntity c where c.garageId = :garageId and c.archivedAt is null"
      + " and (:q is null or lower(c.name) like lower(concat('%', cast(:q as string), '%'))"
      + " or c.phone like concat('%', cast(:q as string), '%'))")
  Page<CustomerEntity> search(@Param("garageId") Long garageId, @Param("q") String q, Pageable pageable);
}
