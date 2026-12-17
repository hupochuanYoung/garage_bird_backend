package com.tothemoon.repository;

import com.tothemoon.entity.CustomerVehicleEntity;

import java.util.List;

public interface CustomerVehicleRepository extends TenantRepository<CustomerVehicleEntity> {

  List<CustomerVehicleEntity> findByGarageIdAndCustomerIdAndEndedAtIsNull(Long garageId, Long customerId);

  List<CustomerVehicleEntity> findByGarageIdAndVehicleIdAndEndedAtIsNullOrderByIdAsc(Long garageId, Long vehicleId);

  List<CustomerVehicleEntity> findByGarageIdAndVehicleIdAndCustomerIdAndEndedAtIsNull(Long garageId, Long vehicleId, Long customerId);
}
