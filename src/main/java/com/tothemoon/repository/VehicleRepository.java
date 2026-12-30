package com.tothemoon.repository;

import com.tothemoon.entity.VehicleEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends TenantRepository<VehicleEntity> {
  @Override
  default VehicleEntity getOrThrow(Long garageId, Long id) {
    return findByGarageIdAndId(garageId, id).filter(row -> row.getDeletedAt() == null)
        .orElseThrow(com.tothemoon.util.Preconditions::missing);
  }

  interface CatalogRow {
    Long getMakeId();
    String getName();
    String getIcon();
    String[] getAliases();
    Long getModelId();
    String getModelName();
  }

  // Keep makes without models, and fetch each model ID alongside its name.
  @Query(value = """
      SELECT make.id AS "makeId", make.name, make.icon, make.aliases,
             model.id AS "modelId", model.name AS "modelName"
      FROM vehicle_make make LEFT JOIN vehicle_model model ON model.make_id = make.id
      ORDER BY make.name, make.id, model.name, model.id
      """, nativeQuery = true)
  List<CatalogRow> findVehicleCatalog();

  @Query(value = """
      SELECT * FROM vehicle
      WHERE garage_id = :garageId AND deleted_at IS NULL AND strpos(reg_number_normalized, :term) > 0
      ORDER BY (reg_number_normalized = :term) DESC, strpos(reg_number_normalized, :term), id
      LIMIT 10
      """, nativeQuery = true)
  List<VehicleEntity> searchByRegistration(@Param("garageId") long garageId, @Param("term") String term);

  List<VehicleEntity> findByGarageIdAndIdIn(long garageId, List<Long> ids);

  Optional<VehicleEntity> findByGarageIdAndRegCountryAndRegNumberNormalized(Long garageId, String regCountry, String regNumberNormalized);

  Optional<VehicleEntity> findByGarageIdAndVin(Long garageId, String vin);

  /**
   * @param customerId null = any vehicle, otherwise vehicles currently linked to that customer
   * @param pattern    null = no text filter, otherwise a lower-case LIKE pattern such as {@code %abc%}
   * @param regPattern LIKE pattern over the normalised registration; only used together with {@code pattern}
   */
  @Query("select v from VehicleEntity v where v.garageId = :garageId"
    + " and ((:deleted = true and v.deletedAt is not null) or (:deleted = false and v.deletedAt is null))"
    + " and (cast(:customerId as long) is null or exists (select l.id from CustomerVehicleEntity l"
    + " where l.garageId = v.garageId and l.vehicleId = v.id and l.customerId = :customerId and l.endedAt is null))"
    + " and (cast(:pattern as string) is null or lower(v.make) like cast(:pattern as string)"
    + " or lower(v.model) like cast(:pattern as string) or lower(v.vin) like cast(:pattern as string)"
    + " or v.regNumberNormalized like cast(:regPattern as string))"
    + " order by v.id")
  Page<VehicleEntity> filter(@Param("garageId") Long garageId, @Param("deleted") boolean deleted, @Param("customerId") Long customerId, @Param("pattern") String pattern, @Param("regPattern") String regPattern, Pageable pageable);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from VehicleEntity e where e.garageId = :g and e.id in :ids and e.deletedAt is null order by e.id")
  List<VehicleEntity> lockForDeletion(@Param("g") long garageId, @Param("ids") List<Long> ids);

  @Query(value = """
      select distinct vehicle_id from request
      where garage_id = :g and vehicle_id in (:ids)
      """, nativeQuery = true)
  List<Long> idsWithRequests(@Param("g") long garageId, @Param("ids") List<Long> ids);

  @Query(value = """
      select distinct vehicle_id from job
      where garage_id = :g and vehicle_id in (:ids)
      """, nativeQuery = true)
  List<Long> idsWithJobs(@Param("g") long garageId, @Param("ids") List<Long> ids);

  @Query(value = """
      select distinct vehicle_id from customer_vehicle
      where garage_id = :g and vehicle_id in (:ids) and ended_at is not null
      """, nativeQuery = true)
  List<Long> idsWithEndedLinks(@Param("g") long garageId, @Param("ids") List<Long> ids);
}
