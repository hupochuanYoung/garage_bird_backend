package com.tothemoon.repository;

import com.tothemoon.entity.CustomerVehicleEntity;

import java.util.List;

public interface CustomerVehicleRepository extends TenantRepository<CustomerVehicleEntity> {

  List<CustomerVehicleEntity> findByGarageIdAndCustomerIdAndVehicleId(Long garageId, Long customerId, Long vehicleId);

  List<CustomerVehicleEntity> findByGarageIdAndVehicleIdAndEndedAtIsNullOrderByIdAsc(Long garageId, Long vehicleId);
}
