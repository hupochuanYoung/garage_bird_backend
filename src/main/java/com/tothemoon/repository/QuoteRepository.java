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
  @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true)
  @Query(value = """
      insert into quote_revision (garage_id, quote_id, revision, currency, subtotal_cents,
          vat_total_cents, total_cents, snapshot_json, user_id, user_snapshot_json, published_at)
      select q.garage_id, q.id, q.revision, q.currency, q.subtotal_cents, q.vat_total_cents,
          q.total_cents, cast(:payload as jsonb), actor->>'id', actor->'snapshot', q.published_at
      from quote q cross join (select cast(nullif(current_setting('garage.actor',true),'') as jsonb) actor) identity_data
      where q.garage_id=:g and q.id=:id and q.deleted_at is null and q.status='PUBLISHED'
        and actor->>'type'='USER'
      """, nativeQuery = true)
  int appendRevision(@Param("g") long garageId, @Param("id") long quoteId, @Param("payload") String payload);

  interface RevisionRow {
    Long getQuoteId();
    String getQuoteNumber();
    Integer getRevision();
    String getCurrency();
    Long getSubtotalCents();
    Long getVatTotalCents();
    Long getTotalCents();
    Long getPreviousTotalCents();
    Instant getPublishedAt();
    String getPayload();
  }

  String SUMMARY = """
      select current_version.quote_id as "quoteId", current_version.snapshot_json->>'quote_number' as "quoteNumber",
          current_version.revision, current_version.currency, current_version.subtotal_cents as "subtotalCents",
          current_version.vat_total_cents as "vatTotalCents", current_version.total_cents as "totalCents",
          previous.total_cents as "previousTotalCents", current_version.published_at as "publishedAt"
      """;
  String HISTORY = """
      from quote_revision current_version left join quote_revision previous
        on previous.garage_id=current_version.garage_id and previous.quote_id=current_version.quote_id
        and previous.revision=current_version.revision-1 and previous.currency=current_version.currency
      where current_version.garage_id=:g and current_version.quote_id=:id
      """;

  @Query(value = SUMMARY + HISTORY + " order by current_version.revision desc",
      countQuery = "select count(*) from quote_revision where garage_id=:g and quote_id=:id", nativeQuery = true)
  Page<RevisionRow> revisions(@Param("g") long garageId, @Param("id") long quoteId, Pageable page);

  @Query(value = SUMMARY + ", cast(current_version.snapshot_json as text) as payload " + HISTORY
      + " and current_version.revision=:revision", nativeQuery = true)
  Optional<RevisionRow> revision(@Param("g") long garageId, @Param("id") long quoteId,
      @Param("revision") int revision);

  @Query(value = "select distinct quote_id from quote_revision where garage_id=:g and quote_id in (:ids)", nativeQuery = true)
  List<Long> idsWithRevisions(@Param("g") long garageId, @Param("ids") List<Long> ids);

  List<QuoteEntity> findByGarageIdAndRequestIdIn(Long garageId, List<Long> requestIds);

  Optional<QuoteEntity> findByGarageIdAndRequestId(Long garageId, Long requestId);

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
   * Apply expiry before pagination without mutating quotes on reads.
   */
  @Query("select q from QuoteEntity q where q.garageId = :garageId"
    + " and (cast(:createdFrom as Instant) is null or q.createdAt >= :createdFrom)"
    + " and (cast(:createdBefore as Instant) is null or q.createdAt < :createdBefore)"
    + " and (cast(:requestId as long) is null or q.requestId = :requestId)"
    + " and (:status is null or q.status = :status and (q.status <> :published or q.validUntil > :now)"
    + " or :status = :expired and q.status = :published and q.validUntil <= :now)"
    + " order by q.id desc")
  Page<QuoteEntity> filter(@Param("garageId") Long garageId, @Param("requestId") Long requestId, @Param("status") QuoteStatus status,
                           @Param("published") QuoteStatus published, @Param("expired") QuoteStatus expired, @Param("now") Instant now,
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
