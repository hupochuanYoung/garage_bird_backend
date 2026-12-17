package com.tothemoon.repository;

import com.tothemoon.entity.VehicleEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface VehicleRepository extends TenantRepository<VehicleEntity> {

  Optional<VehicleEntity> findByGarageIdAndRegCountryAndRegNumberNormalized(Long garageId, String regCountry, String regNumberNormalized);

  Optional<VehicleEntity> findByGarageIdAndVin(Long garageId, String vin);

  /**
   * @param customerId null = any vehicle, otherwise vehicles currently linked to that customer
   * @param pattern    null = no text filter, otherwise a lower-case LIKE pattern such as {@code %abc%}
   * @param regPattern LIKE pattern over the normalised registration; only used together with {@code pattern}
   */
  @Query("select v from VehicleEntity v where v.garageId = :garageId"
    + " and (cast(:customerId as long) is null or exists (select l.id from CustomerVehicleEntity l"
    + " where l.garageId = v.garageId and l.vehicleId = v.id and l.customerId = :customerId and l.endedAt is null))"
    + " and (cast(:pattern as string) is null or lower(v.make) like cast(:pattern as string)"
    + " or lower(v.model) like cast(:pattern as string) or lower(v.vin) like cast(:pattern as string)"
    + " or v.regNumberNormalized like cast(:regPattern as string))"
    + " order by v.id")
  Page<VehicleEntity> filter(@Param("garageId") Long garageId, @Param("customerId") Long customerId, @Param("pattern") String pattern, @Param("regPattern") String regPattern, Pageable pageable);
}
