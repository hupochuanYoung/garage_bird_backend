package com.tothemoon.repository;

import com.tothemoon.entity.CustomerEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CustomerRepository extends TenantRepository<CustomerEntity> {
  @Override
  default CustomerEntity getOrThrow(Long garageId, Long id) {
    return findByGarageIdAndId(garageId, id).filter(row -> row.getDeletedAt() == null)
        .orElseThrow(com.tothemoon.util.Preconditions::missing);
  }


  @Query(value = """
      select * from customer where garage_id=:garageId and deleted_at is null and (
        lower(btrim(email))=:email or
        regexp_replace(regexp_replace(phone, '[^0-9]', '', 'g'), '^0([1-9])', '\\1')=:phone
      ) order by id
      """, nativeQuery = true)
  List<CustomerEntity> candidates(@Param("garageId") long garageId, @Param("email") String email, @Param("phone") String phone);

  @Query(value = """
      SELECT * FROM customer
      WHERE garage_id = :garageId AND deleted_at IS NULL AND strpos(lower(name), :term) > 0
      ORDER BY (lower(name) = :term) DESC, strpos(lower(name), :term), id
      LIMIT 10
      """, nativeQuery = true)
  List<CustomerEntity> searchByName(@Param("garageId") long garageId, @Param("term") String term);

  @Query(value = """
      SELECT * FROM (
        SELECT customer.*, regexp_replace(phone, '[^0-9]', '', 'g') AS digits
        FROM customer WHERE garage_id = :garageId AND deleted_at IS NULL
      ) candidates WHERE strpos(digits, :term) > 0
      ORDER BY (digits = :term) DESC, strpos(digits, :term), id
      LIMIT 10
      """, nativeQuery = true)
  List<CustomerEntity> searchByPhone(@Param("garageId") long garageId, @Param("term") String term);

  List<CustomerEntity> findByGarageIdAndIdInAndDeletedAtIsNull(long garageId, List<Long> ids);

  /**
   * Shared phones are expected: callers must present all candidates, never auto-merge.
   */
  List<CustomerEntity> findByGarageIdAndPhoneAndDeletedAtIsNull(Long garageId, String phone);

  /**
   * @param onlyDeleted true = deleted customers only
   * @param onlyActive   true = non-deleted customers only (both false = everyone)
   * @param pattern      null = no text filter, otherwise a lower-case LIKE pattern such as {@code %abc%}
   */
  @Query("select c from CustomerEntity c where c.garageId = :garageId"
    + " and (:onlyDeleted = false or c.deletedAt is not null)"
    + " and (:onlyActive = false or c.deletedAt is null)"
    + " and (cast(:pattern as string) is null or lower(c.name) like cast(:pattern as string)"
    + " or c.phone like cast(:pattern as string) or lower(c.email) like cast(:pattern as string))"
    + " order by c.id")
  Page<CustomerEntity> filter(@Param("garageId") Long garageId, @Param("onlyDeleted") boolean onlyDeleted, @Param("onlyActive") boolean onlyActive, @Param("pattern") String pattern, Pageable pageable);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from CustomerEntity e where e.garageId = :g and e.id in :ids and e.deletedAt is null order by e.id")
  List<CustomerEntity> lockForDeletion(@Param("g") long garageId, @Param("ids") List<Long> ids);

  @Query(value = """
      select distinct customer_id from request
      where garage_id = :g and customer_id in (:ids)
      """, nativeQuery = true)
  List<Long> idsWithRequests(@Param("g") long garageId, @Param("ids") List<Long> ids);

  @Query(value = """
      select distinct customer_id from job
      where garage_id = :g and customer_id in (:ids)
      """, nativeQuery = true)
  List<Long> idsWithJobs(@Param("g") long garageId, @Param("ids") List<Long> ids);

  @Query(value = """
      select distinct customer_id from customer_vehicle
      where garage_id = :g and customer_id in (:ids) and ended_at is not null
      """, nativeQuery = true)
  List<Long> idsWithEndedLinks(@Param("g") long garageId, @Param("ids") List<Long> ids);
}
