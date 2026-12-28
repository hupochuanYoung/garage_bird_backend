package com.tothemoon.repository;

import com.tothemoon.entity.RequestEntity;
import com.tothemoon.enums.QuoteStatus;
import com.tothemoon.enums.RequestStatus;
import com.tothemoon.enums.RequestType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface RequestRepository extends TenantRepository<RequestEntity> {

  Optional<RequestEntity> findByGarageIdAndRequestNumber(Long garageId, String requestNumber);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select r from RequestEntity r where r.garageId = :garageId and r.id = :id")
  Optional<RequestEntity> findForUpdate(@Param("garageId") Long garageId, @Param("id") Long id);

  /**
   * List filter. {@code type}, {@code status} and {@code pattern} are optional (null = not applied).
   *
   * @param awaitingBooking null for no filter, otherwise match the derived booking flag
   * @param accepted        the quote status that counts as accepted (only used with {@code awaitingBooking})
   * @param pattern         lower-case LIKE pattern such as {@code %abc%}
   */
  @Query("select r from RequestEntity r where r.garageId = :garageId"
    + " and (cast(:createdFrom as Instant) is null or r.createdAt >= :createdFrom)"
    + " and (cast(:createdBefore as Instant) is null or r.createdAt < :createdBefore)"
    + " and (:type is null or r.type = :type)"
    + " and (:status is null or r.status = :status)"
    + " and (cast(:awaitingBooking as boolean) is null or :awaitingBooking = case when exists (select q.id from QuoteEntity q where q.garageId = r.garageId and q.requestId = r.id and q.status = :accepted)"
    + " and not exists (select j.id from JobEntity j where j.garageId = r.garageId and j.requestId = r.id) then true else false end)"
    + " and (cast(:pattern as string) is null or lower(r.requestNumber) like cast(:pattern as string)"
    + " or lower(cast(r.customerSnapshotJson as String)) like cast(:pattern as string)"
    + " or lower(cast(r.vehicleSnapshotJson as String)) like cast(:pattern as string))"
    + " order by r.createdAt desc, r.id desc")
  Page<RequestEntity> filter(@Param("garageId") Long garageId, @Param("type") RequestType type, @Param("status") RequestStatus status,
                             @Param("awaitingBooking") Boolean awaitingBooking, @Param("accepted") QuoteStatus accepted,
                             @Param("pattern") String pattern,
      @Param("createdFrom") Instant createdFrom, @Param("createdBefore") Instant createdBefore, Pageable pageable);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from RequestEntity e where e.garageId = :g and e.id in :ids and e.deletedAt is null order by e.id")
  List<RequestEntity> lockForDeletion(@Param("g") long garageId, @Param("ids") List<Long> ids);

  @Query(value = """
      select distinct request_id from job where garage_id = :g and request_id in (:ids)
      """, nativeQuery = true)
  List<Long> idsWithJobs(@Param("g") long garageId, @Param("ids") List<Long> ids);
}
