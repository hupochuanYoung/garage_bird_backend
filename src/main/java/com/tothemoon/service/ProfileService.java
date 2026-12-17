package com.tothemoon.service;

import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.customer.CustomerDTO;
import com.tothemoon.dto.service.ServiceDTO;
import com.tothemoon.dto.vehicle.CustomerVehicleDTO;
import com.tothemoon.dto.vehicle.VehicleDTO;
import com.tothemoon.entity.CustomerEntity;
import com.tothemoon.entity.CustomerVehicleEntity;
import com.tothemoon.entity.GarageServiceEntity;
import com.tothemoon.entity.VehicleEntity;
import com.tothemoon.enums.PricingType;
import com.tothemoon.enums.ServiceCategory;
import com.tothemoon.mapper.CustomerMapper;
import com.tothemoon.mapper.ServiceCatalogMapper;
import com.tothemoon.mapper.VehicleMapper;
import com.tothemoon.repository.*;
import com.tothemoon.util.TextUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import static com.tothemoon.util.Preconditions.*;

@Service
@Transactional
public class ProfileService {
  private final GarageRepository garages;
  private final CustomerRepository customers;
  private final VehicleRepository vehicles;
  private final CustomerVehicleRepository links;
  private final GarageServiceRepository catalog;
  private final CustomerMapper cm;
  private final VehicleMapper vm;
  private final ServiceCatalogMapper sm;

  public ProfileService(GarageRepository garages, CustomerRepository customers, VehicleRepository vehicles, CustomerVehicleRepository links, GarageServiceRepository catalog, CustomerMapper cm, VehicleMapper vm, ServiceCatalogMapper sm) {
    this.garages = garages;
    this.customers = customers;
    this.vehicles = vehicles;
    this.links = links;
    this.catalog = catalog;
    this.cm = cm;
    this.vm = vm;
    this.sm = sm;
  }

  public PageDTO<CustomerDTO> customers(long g, String search, Boolean archived, int p, int size) {
    return toPage(customers.filter(g, Boolean.TRUE.equals(archived), Boolean.FALSE.equals(archived), TextUtils.likePattern(search), pageable(p, size)), e -> cm.toDto(e, false));
  }

  public CustomerDTO customer(long g, long id) {
    return cm.toDto(customers.getOrThrow(g, id), true);
  }

  public CustomerEntity createCustomer(long g, CustomerDTO in) {
    garages.lockOrThrow(g);
    require(in.archivedAt() == null, "New customer cannot be archived");
    require(TextUtils.trimToNull(in.name()) != null || TextUtils.trimToNull(in.phone()) != null || TextUtils.trimToNull(in.email()) != null, "Customer identity required");
    return customers.saveAndFlush(cm.fromCreate(g, in));
  }

  public CustomerDTO create(long g, CustomerDTO in) {
    return cm.toDto(createCustomer(g, in), true);
  }

  public CustomerDTO update(long g, long id, CustomerDTO in) {
    garages.lockOrThrow(g);
    CustomerEntity e = customers.getOrThrow(g, id);
    require(TextUtils.trimToNull(in.name()) != null || TextUtils.trimToNull(in.phone()) != null || TextUtils.trimToNull(in.email()) != null, "Customer identity required");
    cm.applyUpdate(e, in);
    return cm.toDto(e, true);
  }

  public PageDTO<VehicleDTO> vehicles(long g, String search, Long customerId, int p, int size) {
    if (customerId != null) customers.getOrThrow(g, customerId);
    String reg = TextUtils.normalizeReg(search);
    return toPage(vehicles.filter(g, customerId, TextUtils.likePattern(search), reg == null ? null : "%" + reg + "%", pageable(p, size)), e -> vm.toDto(e, false));
  }

  public VehicleDTO vehicle(long g, long id) {
    return vm.toDto(vehicles.getOrThrow(g, id), true);
  }

  private void vehicleIdentity(VehicleEntity e) {
    require(e.getRegNumberNormalized() != null || e.getVin() != null || (e.getMake() != null && e.getModel() != null), "Minimal vehicle identity required");
    if (e.getRegNumberNormalized() != null)
      conflict(vehicles.findByGarageIdAndRegCountryAndRegNumberNormalized(e.getGarageId(), e.getRegCountry(), e.getRegNumberNormalized()).filter(v -> !Objects.equals(e.getId(), v.getId())).isEmpty(), "Vehicle registration already exists");
    if (e.getVin() != null)
      conflict(vehicles.findByGarageIdAndVin(e.getGarageId(), e.getVin()).filter(v -> !Objects.equals(e.getId(), v.getId())).isEmpty(), "VIN already exists");
  }

  public VehicleEntity createVehicle(long g, VehicleDTO in) {
    garages.lockOrThrow(g);
    VehicleEntity e = vm.fromCreate(g, in);
    vehicleIdentity(e);
    return vehicles.saveAndFlush(e);
  }

  public VehicleDTO create(long g, VehicleDTO in) {
    return vm.toDto(createVehicle(g, in), true);
  }

  public VehicleDTO update(long g, long id, VehicleDTO in) {
    garages.lockOrThrow(g);
    VehicleEntity e = vehicles.getOrThrow(g, id);
    vm.applyUpdate(e, in);
    vehicleIdentity(e);
    return vm.toDto(e, true);
  }

  public List<CustomerVehicleDTO> links(long g, long vid) {
    vehicles.getOrThrow(g, vid);
    return links.findByGarageIdAndVehicleIdAndEndedAtIsNullOrderByIdAsc(g, vid).stream().map(cm::toLinkDto).toList();
  }

  public CustomerVehicleDTO link(long g, long vid, long cid, CustomerVehicleDTO in) {
    garages.lockOrThrow(g);
    vehicles.getOrThrow(g, vid);
    customers.getOrThrow(g, cid);
    CustomerVehicleEntity l = links.findByGarageIdAndVehicleIdAndCustomerIdAndEndedAtIsNull(g, vid, cid).stream().findFirst().orElse(null);
    if (l == null) {
      l = new CustomerVehicleEntity();
      l.setGarageId(g);
      l.setCustomerId(cid);
      l.setVehicleId(vid);
      l.setRelationship(in.relationship());
      links.saveAndFlush(l);
    } else l.setRelationship(in.relationship());
    return cm.toLinkDto(l);
  }

  public void unlink(long g, long vid, long cid) {
    garages.lockOrThrow(g);
    vehicles.getOrThrow(g, vid);
    customers.getOrThrow(g, cid);
    links.findByGarageIdAndVehicleIdAndCustomerIdAndEndedAtIsNull(g, vid, cid).forEach(l -> l.setEndedAt(Instant.now()));
  }

  public List<ServiceDTO> services(long g, String search, ServiceCategory category, Boolean active) {
    return catalog.filter(g, category, active != null, Boolean.TRUE.equals(active), TextUtils.likePattern(search)).stream().map(sm::toDto).toList();
  }

  public ServiceDTO service(long g, long id) {
    return sm.toDto(catalog.getOrThrow(g, id));
  }

  private void serviceValid(GarageServiceEntity e) {
    require(e.getName() != null && e.getPricingType() != null, "Name and pricing type required");
    require((e.getPricingType() != PricingType.FIXED && e.getPricingType() != PricingType.FROM) || e.getDefaultPriceCents() != null, "Price required");
    require(!Boolean.TRUE.equals(e.getBookableOnline()) || (Boolean.TRUE.equals(e.getActive()) && Boolean.TRUE.equals(e.getVisibleOnline())), "Bookable requires active and visible");
  }

  public ServiceDTO create(long g, ServiceDTO in) {
    garages.lockOrThrow(g);
    GarageServiceEntity e = sm.fromUpsert(g, in);
    serviceValid(e);
    return sm.toDto(catalog.saveAndFlush(e));
  }

  public ServiceDTO update(long g, long id, ServiceDTO in) {
    garages.lockOrThrow(g);
    GarageServiceEntity e = catalog.getOrThrow(g, id);
    sm.applyUpsert(e, in);
    serviceValid(e);
    return sm.toDto(e);
  }
}
