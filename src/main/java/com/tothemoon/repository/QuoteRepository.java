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
  @org.springframework.data.jpa.repository.Modifying
  @Query(value = """
      insert into audit_log (garage_id, entity_type, entity_id, action, actor_type,
                             user_id, user_snapshot_json, changes_json, created_at)
      select q.garage_id, 'QUOTE', q.id, 'REVISE', coalesce(actor->>'type','SYSTEM'),
             actor->>'id', actor->'snapshot',
             jsonb_build_object('before', (to_jsonb(q) - 'public_token_hash' - 'public_token_expires_at')
               || jsonb_build_object('items', coalesce((
                 select jsonb_agg(to_jsonb(i) order by i.sort_order,i.id)
                 from quote_item i where i.garage_id=q.garage_id and i.quote_id=q.id
                   and i.deleted_at is null), cast('[]' as jsonb)))), clock_timestamp()
      from quote q cross join (select cast(nullif(current_setting('garage.actor',true),'') as jsonb) actor) a
      where q.garage_id=:g and q.id=:id and q.deleted_at is null
      """, nativeQuery = true)
  int preservePublished(@Param("g") long garageId, @Param("id") long quoteId);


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
