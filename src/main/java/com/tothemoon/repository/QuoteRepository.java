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
public interface QuoteRepository extends Repository<QuoteEntity, Long> {

  <S extends QuoteEntity> S save(S entity);

  Optional<QuoteEntity> findByGarageIdAndId(Long garageId, Long id);

  boolean existsByGarageIdAndId(Long garageId, Long id);

  Page<QuoteEntity> findByGarageId(Long garageId, Pageable pageable);

  List<QuoteEntity> findByGarageIdAndRequestIdOrderByVersionAsc(Long garageId, Long requestId);

  Optional<QuoteEntity> findFirstByGarageIdAndRequestIdOrderByVersionDesc(Long garageId, Long requestId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select q from QuoteEntity q where q.garageId = :garageId and q.id = :id")
  Optional<QuoteEntity> findForUpdate(@Param("garageId") Long garageId, @Param("id") Long id);

  /** Public portal lookup: callers must still check status, validity and expiry. */
  Optional<QuoteEntity> findByPublicTokenHash(String publicTokenHash);
}
