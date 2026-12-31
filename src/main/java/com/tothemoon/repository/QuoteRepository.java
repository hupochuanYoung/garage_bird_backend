package com.tothemoon.repository;

import com.tothemoon.entity.QuoteEntity;
import com.tothemoon.enums.*;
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
  @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true)
  @Query(value = """
      insert into quote_revision (garage_id, quote_id, revision, currency, subtotal_cents,
          vat_total_cents, total_cents, quote_snapshot, user_id, user_snapshot, published_at)
      select q.garage_id, q.id, q.revision, q.currency, q.subtotal_cents, q.vat_total_cents,
          q.total_cents, cast(:payload as jsonb), :actor, cast(:identity as jsonb), q.published_at
      from quote q
      where q.garage_id=:g and q.id=:id and q.deleted_at is null and q.status='PUBLISHED'
      """, nativeQuery = true)
  int appendRevision(@Param("g") long garageId, @Param("id") long quoteId, @Param("payload") String payload,
      @Param("actor") String actor, @Param("identity") String identity);

  @Query(value = """
      select cast(quote_snapshot as text) from quote_revision
      where garage_id=:g and quote_id=:id and revision=:revision
      """, nativeQuery = true)
  Optional<String> revision(@Param("g") long garageId, @Param("id") long quoteId,
      @Param("revision") int revision);

  @Query(value = "select distinct quote_id from quote_revision where garage_id=:g and quote_id in (:ids)", nativeQuery = true)
  List<Long> idsWithRevisions(@Param("g") long garageId, @Param("ids") List<Long> ids);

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
   * Apply expiry before pagination without mutating quotes on reads.
   */
  @Query("select q from QuoteEntity q where q.garageId = :garageId"
    + " and (cast(:createdFrom as Instant) is null or q.createdAt >= :createdFrom)"
    + " and (cast(:createdBefore as Instant) is null or q.createdAt < :createdBefore)"
    + " and (:type is null or q.type = :type) and (:source is null or q.source = :source)"
    + " and (cast(:pattern as string) is null or lower(q.quoteNumber) like cast(:pattern as string)"
    + " or lower(cast(q.customerSnapshot as String)) like cast(:pattern as string)"
    + " or lower(cast(q.vehicleSnapshot as String)) like cast(:pattern as string))"
    + " and (q.status in :statuses and (q.status <> :published or q.validUntil is null or q.validUntil > :now)"
    + " or :includeExpired = true and q.status = :published and q.validUntil <= :now)"
    + " order by q.id desc")
  Page<QuoteEntity> filter(@Param("garageId") Long garageId, @Param("type") QuoteType type,
      @Param("source") IntakeSource source, @Param("pattern") String pattern, @Param("statuses") List<QuoteStatus> statuses,
                           @Param("published") QuoteStatus published, @Param("includeExpired") boolean includeExpired, @Param("now") Instant now,
      @Param("createdFrom") Instant createdFrom, @Param("createdBefore") Instant createdBefore, Pageable pageable);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from QuoteEntity e where e.garageId = :g and e.id in :ids and e.deletedAt is null order by e.id")
  List<QuoteEntity> lockForDeletion(@Param("g") long garageId, @Param("ids") List<Long> ids);

  @Query(value = """
      select distinct quote_id from job where garage_id = :g and quote_id in (:ids)
      """, nativeQuery = true)
  List<Long> idsWithJobs(@Param("g") long garageId, @Param("ids") List<Long> ids);

  @Query(value = """
      select distinct q.quote_id from quote_item q
      join job_item j on j.garage_id = q.garage_id and j.quote_item_id = q.id
      where q.garage_id = :g and q.quote_id in (:ids)
      """, nativeQuery = true)
  List<Long> idsWithJobItems(@Param("g") long garageId, @Param("ids") List<Long> ids);
}
