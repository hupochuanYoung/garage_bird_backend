package com.tothemoon.repository;

import com.tothemoon.entity.GarageServiceEntity;
import com.tothemoon.enums.ServiceCategory;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface GarageServiceRepository extends TenantRepository<GarageServiceEntity> {

  List<GarageServiceEntity> findByGarageIdAndIdIn(Long garageId, List<Long> ids);

  List<GarageServiceEntity> findByGarageIdAndActiveTrueAndVisibleOnlineTrueOrderBySortOrderAscIdAsc(Long garageId);

  /**
   * @param category null = any category
   * @param filterActive when false, {@code active} is ignored (active and inactive services)
   * @param active       the required value of the active flag when {@code filterActive} is true
   * @param pattern  null = no text filter, otherwise a lower-case LIKE pattern such as {@code %abc%}
   */
  @Query("select s from GarageServiceEntity s where s.garageId = :garageId"
    + " and (:category is null or s.category = :category)"
    + " and (:filterActive = false or s.active = :active)"
    + " and (cast(:pattern as string) is null or lower(s.name) like cast(:pattern as string))"
    + " order by s.sortOrder, s.id")
  List<GarageServiceEntity> filter(@Param("garageId") Long garageId, @Param("category") ServiceCategory category, @Param("filterActive") boolean filterActive, @Param("active") boolean active, @Param("pattern") String pattern);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from GarageServiceEntity e where e.garageId = :g and e.id in :ids and e.deletedAt is null order by e.id")
  List<GarageServiceEntity> lockForDeletion(@Param("g") long garageId, @Param("ids") List<Long> ids);

  @Query(value = """
      select service_id from request_item where garage_id = :g and service_id in (:ids)
      union
      select service_id from quote_item where garage_id = :g and service_id in (:ids)
      union
      select service_id from job_item where garage_id = :g and service_id in (:ids)
      """, nativeQuery = true)
  List<Long> referencedIds(@Param("g") long garageId, @Param("ids") List<Long> ids);
}
