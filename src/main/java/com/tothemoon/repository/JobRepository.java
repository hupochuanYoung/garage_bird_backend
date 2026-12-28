package com.tothemoon.repository;

import com.tothemoon.entity.JobEntity;
import com.tothemoon.enums.JobStage;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface JobRepository extends TenantRepository<JobEntity> {
  @Query(value = "select exists(select 1 from job where garage_id=:g and idempotency_key=:key and deleted_at is not null)", nativeQuery = true)
  boolean wasDeleted(@Param("g") long garageId, @Param("key") String key);


  interface LookupPair {
    Long getSourceId();
    Long getRelatedId();
  }

  // An active link without a visit sorts after vehicles/customers seen on a job.
  @Query(value = """
      SELECT CASE WHEN :byVehicle THEN vehicle_id ELSE customer_id END AS "sourceId",
             CASE WHEN :byVehicle THEN customer_id ELSE vehicle_id END AS "relatedId"
      FROM (
        SELECT customer_id, vehicle_id, created_at AS visited FROM job WHERE garage_id = :garageId AND deleted_at IS NULL
        UNION ALL
        SELECT customer_id, vehicle_id, NULL FROM customer_vehicle
        WHERE garage_id = :garageId AND ended_at IS NULL
      ) pairs
      WHERE (CASE WHEN :byVehicle THEN vehicle_id ELSE customer_id END) IN (:ids)
      GROUP BY 1, 2 ORDER BY max(visited) DESC NULLS LAST, 2
      """, nativeQuery = true)
  List<LookupPair> findLookupPairs(@Param("garageId") long garageId, @Param("ids") List<Long> ids,
                                   @Param("byVehicle") boolean byVehicle);

  List<JobEntity> findByGarageIdAndScheduledDateAndStageInOrderByIdDesc(
    Long garageId, LocalDate date, Collection<JobStage> stages);

  interface DayCount {
    LocalDate getBoardDate();
    long getTotal();
  }

  @Query("select j.scheduledDate as boardDate, count(j) as total from JobEntity j where j.garageId = :garageId"
    + " and j.scheduledDate between :start and :endDate and j.stage in :stages group by j.scheduledDate")
  List<DayCount> boardCounts(@Param("garageId") Long garageId, @Param("start") LocalDate start,
                             @Param("endDate") LocalDate endDate, @Param("stages") Collection<JobStage> stages);

  Optional<JobEntity> findByGarageIdAndRequestId(Long garageId, Long requestId);

  @Query("select j.requestId from JobEntity j where j.garageId = :garageId and j.requestId in :ids")
  List<Long> convertedRequestIds(@Param("garageId") Long garageId, @Param("ids") List<Long> ids);

  boolean existsByGarageIdAndRequestId(Long garageId, Long requestId);

  Optional<JobEntity> findByGarageIdAndQuoteId(Long garageId, Long quoteId);


  Optional<JobEntity> findByGarageIdAndJobNumber(Long garageId, String jobNumber);

  Optional<JobEntity> findByGarageIdAndIdempotencyKey(Long garageId, String idempotencyKey);

  List<JobEntity> findByGarageIdAndStage(Long garageId, JobStage stage);

  /**
   * Confirmed jobs on the day that consume capacity (excludes the given stages, e.g. CANCELLED).
   */
  @Query("select count(j) from JobEntity j where j.garageId = :garageId and j.scheduledDate = :date and j.stage not in :excluded")
  long countCapacityUsed(@Param("garageId") Long garageId, @Param("date") LocalDate date, @Param("excluded") Collection<JobStage> excluded);

  /**
   * Same as {@link #countCapacityUsed} but ignores one job, used when that job is being moved.
   */
  @Query("select count(j) from JobEntity j where j.garageId = :garageId and j.scheduledDate = :date and j.stage not in :excluded and j.id <> :ignoredId")
  long countCapacityUsedExcluding(@Param("garageId") Long garageId, @Param("date") LocalDate date, @Param("excluded") Collection<JobStage> excluded, @Param("ignoredId") Long ignoredId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select j from JobEntity j where j.garageId = :garageId and j.id = :id")
  Optional<JobEntity> findForUpdate(@Param("garageId") Long garageId, @Param("id") Long id);

  /**
   * List filter. Every filter except {@code stages} is optional (null = not applied).
   *
   * @param stages  stages to include; pass every stage for "no stage filter"
   * @param pattern lower-case LIKE pattern such as {@code %abc%}
   */
  @Query("select j from JobEntity j where j.garageId = :garageId"
    + " and (cast(:date as LocalDate) is null or j.scheduledDate = :date)"
    + " and (cast(:from as LocalDate) is null or j.scheduledDate >= :from)"
    + " and (cast(:to as LocalDate) is null or j.scheduledDate <= :to)"
    + " and j.stage in :stages"
    + " and (cast(:customerId as long) is null or j.customerId = :customerId)"
    + " and (cast(:vehicleId as long) is null or j.vehicleId = :vehicleId)"
    + " and (cast(:pattern as string) is null or lower(j.jobNumber) like cast(:pattern as string)"
    + " or lower(cast(j.customerSnapshotJson as String)) like cast(:pattern as string)"
    + " or lower(cast(j.vehicleSnapshotJson as String)) like cast(:pattern as string)"
    + " or exists (select c.id from CustomerEntity c where c.garageId = j.garageId and c.id = j.customerId and c.deletedAt is null"
    + " and (lower(c.name) like cast(:pattern as string) or c.phone like cast(:pattern as string)))"
    + " or exists (select v.id from VehicleEntity v where v.garageId = j.garageId and v.id = j.vehicleId and v.deletedAt is null"
    + " and (lower(v.regNumber) like cast(:pattern as string) or lower(v.make) like cast(:pattern as string)"
    + " or lower(v.model) like cast(:pattern as string))))"
    + " order by j.scheduledDate desc nulls last, j.id desc")
  Page<JobEntity> filter(@Param("garageId") Long garageId, @Param("date") LocalDate date, @Param("from") LocalDate from, @Param("to") LocalDate to,
                         @Param("stages") Collection<JobStage> stages, @Param("customerId") Long customerId, @Param("vehicleId") Long vehicleId,
                         @Param("pattern") String pattern, Pageable pageable);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from JobEntity e where e.garageId = :g and e.id in :ids and e.deletedAt is null order by e.id")
  List<JobEntity> lockForDeletion(@Param("g") long garageId, @Param("ids") List<Long> ids);

  @Query(value = """
      select job_id from job_status_change where garage_id = :g and job_id in (:ids)
      group by job_id having count(*) = 1 and bool_and(from_stage is null and to_stage = 'BOOKED')
      """, nativeQuery = true)
  List<Long> idsWithOnlyInitialBooking(@Param("g") long garageId, @Param("ids") List<Long> ids);

  @Query(value = """
      select distinct job_id from job_item
      where garage_id = :g and job_id in (:ids) and status <> 'PENDING'
      """, nativeQuery = true)
  List<Long> idsWithNonPendingItems(@Param("g") long garageId, @Param("ids") List<Long> ids);
}
