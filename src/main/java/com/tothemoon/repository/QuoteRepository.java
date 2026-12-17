package com.tothemoon.repository;

import com.tothemoon.entity.QuoteEntity;
import com.tothemoon.enums.QuoteStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface QuoteRepository extends TenantRepository<QuoteEntity> {

  List<QuoteEntity> findByGarageIdAndRequestIdOrderByVersionAsc(Long garageId, Long requestId);

  List<QuoteEntity> findByGarageIdAndRequestIdOrderByVersionDesc(Long garageId, Long requestId);

  Optional<QuoteEntity> findFirstByGarageIdAndRequestIdOrderByVersionDesc(Long garageId, Long requestId);

  boolean existsByGarageIdAndRequestIdAndStatus(Long garageId, Long requestId, QuoteStatus status);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select q from QuoteEntity q where q.garageId = :garageId and q.id = :id")
  Optional<QuoteEntity> findForUpdate(@Param("garageId") Long garageId, @Param("id") Long id);

  Optional<QuoteEntity> findByPublicTokenHash(String publicTokenHash);

  /**
   * Garage of a public quote link, read without loading the quote so it can be loaded fresh after the garage is locked.
   */
  @Query("select q.garageId from QuoteEntity q where q.publicTokenHash = :hash")
  Optional<Long> findGarageIdByPublicTokenHash(@Param("hash") String hash);

  /**
   * List filter. Every filter is optional (null = not applied).
   *
   * @param validAfter when set, only quotes whose {@code validUntil} is later than this instant
   */
  @Query("select q from QuoteEntity q where q.garageId = :garageId"
    + " and (cast(:requestId as long) is null or q.requestId = :requestId)"
    + " and (:status is null or q.status = :status)"
    + " and (cast(:validAfter as Instant) is null or q.validUntil > :validAfter)"
    + " order by q.id desc")
  Page<QuoteEntity> filter(@Param("garageId") Long garageId, @Param("requestId") Long requestId, @Param("status") QuoteStatus status, @Param("validAfter") Instant validAfter, Pageable pageable);
}
