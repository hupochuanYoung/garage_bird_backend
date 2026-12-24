package com.tothemoon.service;

import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.customer.CustomerDTO;
import com.tothemoon.dto.service.ServiceDTO;
import com.tothemoon.dto.vehicle.VehicleCatalogDTO;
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
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.HashMap;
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
    require(!Boolean.TRUE.equals(in.archived()), "New customer cannot be archived");
    require(TextUtils.trimToNull(in.name()) != null || TextUtils.trimToNull(in.phone()) != null || TextUtils.trimToNull(in.email()) != null, "Customer identity required");
    return customers.saveAndFlush(cm.fromCreate(g, in));
  }

  public CustomerDTO update(long g, long id, CustomerDTO in) {
    garages.lockOrThrow(g);
    CustomerEntity customer = customers.getOrThrow(g, id);
    require(TextUtils.trimToNull(in.name()) != null || TextUtils.trimToNull(in.phone()) != null || TextUtils.trimToNull(in.email()) != null, "Customer identity required");
    cm.applyUpdate(customer, in);
    return cm.toDto(customer, true);
  }

  @Transactional(readOnly = true)
  public VehicleCatalogDTO vehicleCatalog() {
    var makes = vehicles.findVehicleCatalog().stream().map(make -> {
      String path = make.getIcon() == null ? null : "/vehicle-makes/" + make.getIcon();
      if (path != null && !new ClassPathResource("static" + path).exists()) path = null;
      return new VehicleCatalogDTO.Make(make.getName(), path, List.of(make.getAliases()), List.of(make.getModels()));
    }).toList();
    return new VehicleCatalogDTO(makes);
  }

  public PageDTO<VehicleDTO> vehicles(long g, String search, Long customerId, int p, int size) {
    if (customerId != null) customers.getOrThrow(g, customerId);
    String reg = TextUtils.normalizeReg(search);
    return toPage(vehicles.filter(g, customerId, TextUtils.likePattern(search), reg == null ? null : "%" + reg + "%", pageable(p, size)), e -> vm.toDto(e, null));
  }

  public VehicleDTO vehicle(long g, long id) {
    var vehicle = vehicles.getOrThrow(g, id);
    var customers = links.findByGarageIdAndVehicleIdAndEndedAtIsNullOrderByIdAsc(g, id).stream()
      .map(link -> new VehicleDTO.CustomerLink(link.getCustomerId(), link.getRelationship())).toList();
    return vm.toDto(vehicle, customers);
  }

  private void vehicleIdentity(VehicleEntity vehicle) {
    require(vehicle.getRegNumberNormalized() != null || vehicle.getVin() != null || (vehicle.getMake() != null && vehicle.getModel() != null), "Minimal vehicle identity required");
    if (vehicle.getRegNumberNormalized() != null)
      conflict(vehicles.findByGarageIdAndRegCountryAndRegNumberNormalized(vehicle.getGarageId(), vehicle.getRegCountry(), vehicle.getRegNumberNormalized()).filter(v -> !Objects.equals(vehicle.getId(), v.getId())).isEmpty(), "Vehicle registration already exists");
    if (vehicle.getVin() != null)
      conflict(vehicles.findByGarageIdAndVin(vehicle.getGarageId(), vehicle.getVin()).filter(v -> !Objects.equals(vehicle.getId(), v.getId())).isEmpty(), "VIN already exists");
  }

  public VehicleEntity createVehicle(long g, VehicleDTO in) {
    garages.lockOrThrow(g);
    VehicleEntity vehicle = vm.fromCreate(g, in);
    vehicleIdentity(vehicle);
    return vehicles.saveAndFlush(vehicle);
  }

  public VehicleDTO update(long g, long id, VehicleDTO in) {
    garages.lockOrThrow(g);
    VehicleEntity vehicle = vehicles.getOrThrow(g, id);
    vm.applyUpdate(vehicle, in);
    vehicleIdentity(vehicle);
    replaceLinks(g, id, in.customers());
    return vehicle(g, id);
  }

  private void replaceLinks(long g, long vehicleId, List<VehicleDTO.CustomerLink> desired) {
    if (desired == null) return;
    var active = new HashMap<Long, CustomerVehicleEntity>();
    for (var link : links.findByGarageIdAndVehicleIdAndEndedAtIsNullOrderByIdAsc(g, vehicleId))
      active.put(link.getCustomerId(), link);

    var seen = new java.util.HashSet<Long>();
    for (var row : desired) {
      require(seen.add(row.customerId()), "Duplicate customer link");
      var link = active.remove(row.customerId());
      if (link == null) {
        var customer = customers.getOrThrow(g, row.customerId());
        conflict(customer.getArchivedAt() == null, "Customer is archived");
        link = new CustomerVehicleEntity();
        link.setGarageId(g);
        link.setVehicleId(vehicleId);
        link.setCustomerId(row.customerId());
        link.setRelationship(row.relationship());
        links.save(link);
      } else {
        link.setRelationship(row.relationship());
      }
    }
    var now = Instant.now();
    active.values().forEach(link -> link.setEndedAt(now));
    links.flush();
  }

  public List<ServiceDTO> services(long g, String search, ServiceCategory category, Boolean active) {
    return catalog.filter(g, category, active != null, Boolean.TRUE.equals(active), TextUtils.likePattern(search)).stream().map(sm::toDto).toList();
  }

  private void serviceValid(GarageServiceEntity garageService) {
    require(garageService.getName() != null && garageService.getPricingType() != null, "Name and pricing type required");
    require((garageService.getPricingType() != PricingType.FIXED && garageService.getPricingType() != PricingType.FROM) || garageService.getDefaultPriceCents() != null, "Price required");
    require(!Boolean.TRUE.equals(garageService.getBookableOnline()) || (Boolean.TRUE.equals(garageService.getActive()) && Boolean.TRUE.equals(garageService.getVisibleOnline())), "Bookable requires active and visible");
  }

  public ServiceDTO create(long g, ServiceDTO in) {
    garages.lockOrThrow(g);
    GarageServiceEntity garageService = sm.fromUpsert(g, in);
    serviceValid(garageService);
    return sm.toDto(catalog.saveAndFlush(garageService));
  }

  public ServiceDTO update(long g, long id, ServiceDTO in) {
    garages.lockOrThrow(g);
    GarageServiceEntity garageService = catalog.getOrThrow(g, id);
    sm.applyUpsert(garageService, in);
    serviceValid(garageService);
    return sm.toDto(garageService);
  }
}
