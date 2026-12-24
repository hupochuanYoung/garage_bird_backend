package com.tothemoon.repository;

import com.tothemoon.entity.CustomerEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CustomerRepository extends TenantRepository<CustomerEntity> {

  @Query(value = """
      SELECT * FROM customer
      WHERE garage_id = :garageId AND archived_at IS NULL AND strpos(lower(name), :term) > 0
      ORDER BY (lower(name) = :term) DESC, strpos(lower(name), :term), id
      LIMIT 10
      """, nativeQuery = true)
  List<CustomerEntity> searchByName(@Param("garageId") long garageId, @Param("term") String term);

  @Query(value = """
      SELECT * FROM (
        SELECT customer.*, regexp_replace(phone, '[^0-9]', '', 'g') AS digits
        FROM customer WHERE garage_id = :garageId AND archived_at IS NULL
      ) candidates WHERE strpos(digits, :term) > 0
      ORDER BY (digits = :term) DESC, strpos(digits, :term), id
      LIMIT 10
      """, nativeQuery = true)
  List<CustomerEntity> searchByPhone(@Param("garageId") long garageId, @Param("term") String term);

  List<CustomerEntity> findByGarageIdAndIdInAndArchivedAtIsNull(long garageId, List<Long> ids);

  /**
   * Shared phones are expected: callers must present all candidates, never auto-merge.
   */
  List<CustomerEntity> findByGarageIdAndPhoneAndArchivedAtIsNull(Long garageId, String phone);

  /**
   * @param onlyArchived true = archived customers only
   * @param onlyActive   true = non-archived customers only (both false = everyone)
   * @param pattern      null = no text filter, otherwise a lower-case LIKE pattern such as {@code %abc%}
   */
  @Query("select c from CustomerEntity c where c.garageId = :garageId"
    + " and (:onlyArchived = false or c.archivedAt is not null)"
    + " and (:onlyActive = false or c.archivedAt is null)"
    + " and (cast(:pattern as string) is null or lower(c.name) like cast(:pattern as string)"
    + " or c.phone like cast(:pattern as string) or lower(c.email) like cast(:pattern as string))"
    + " order by c.id")
  Page<CustomerEntity> filter(@Param("garageId") Long garageId, @Param("onlyArchived") boolean onlyArchived, @Param("onlyActive") boolean onlyActive, @Param("pattern") String pattern, Pageable pageable);
}
