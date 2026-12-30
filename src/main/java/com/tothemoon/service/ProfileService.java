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
import com.tothemoon.enums.ServiceOrigin;
import com.tothemoon.enums.VehicleRelationship;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;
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

  public PageDTO<CustomerDTO> customers(long g, String search, Boolean deleted, int p, int size) {
    return toPage(customers.filter(g, Boolean.TRUE.equals(deleted), !Boolean.TRUE.equals(deleted), TextUtils.likePattern(search), pageable(p, size)), e -> cm.toDto(e, false));
  }

  public CustomerDTO customer(long g, long id) {
    return cm.toDto(customers.getOrThrow(g, id), true);
  }

  private static String normalized(String value) {
    var text = TextUtils.trimToNull(value);
    return text == null ? null : text.replaceAll("\\s+", " ").toLowerCase(java.util.Locale.ROOT);
  }

  private static String digits(String value) {
    return value == null ? null : TextUtils.trimToNull(value.replaceAll("[^0-9]", "").replaceFirst("^0(?=[1-9])", ""));
  }

  private static boolean disagrees(String a, String b) {
    return a != null && b != null && !a.equals(b);
  }

  // JobService holds the garage write lock while matching and saving.
  CustomerEntity resolveCustomer(long g, CustomerDTO input, boolean confirmNew) {
    String name = normalized(input.name());
    String phone = digits(input.phone());
    String email = normalized(input.email());
    if (confirmNew || phone == null && email == null) return createCustomer(g, input);
    var matches = customers.candidates(g, email, phone);
    if (matches.isEmpty()) return createCustomer(g, input);
    var candidate = matches.get(0);
    if (matches.size() != 1 || name == null || !name.equals(normalized(candidate.getName()))
        || disagrees(phone, digits(candidate.getPhone())) || disagrees(email, normalized(candidate.getEmail()))) {
      throw new BusinessConflict("CUSTOMER_MATCH_REQUIRED", "Select an existing customer or confirm creation")
          .with("candidateIds", matches.stream().map(CustomerEntity::getId).toList());
    }
    if (TextUtils.trimToNull(candidate.getPhone()) == null) candidate.setPhone(TextUtils.trimToNull(input.phone()));
    if (TextUtils.trimToNull(candidate.getEmail()) == null) candidate.setEmail(TextUtils.trimToNull(input.email()));
    return candidate;
  }

  void linkForIntake(long garageId, long customerId, long vehicleId, Boolean linkVehicle,
                     VehicleRelationship relationship) {
    require(!Boolean.FALSE.equals(linkVehicle) || relationship == null, "Relationship requires a link");
    var history = links.findByGarageIdAndCustomerIdAndVehicleId(garageId, customerId, vehicleId);
    for (var link : history) {
      if (link.getEndedAt() == null) {
        conflict(relationship == null || relationship == link.getRelationship(), "Use vehicle update to change relationship");
        return;
      }
    }
    if (Boolean.FALSE.equals(linkVehicle) || !history.isEmpty() && linkVehicle == null) {
      require(relationship == null, "Explicitly confirm relinking");
      return;
    }
    var link = new CustomerVehicleEntity();
    link.setGarageId(garageId);
    link.setCustomerId(customerId);
    link.setVehicleId(vehicleId);
    link.setRelationship(relationship == null ? VehicleRelationship.UNKNOWN : relationship);
    links.saveAndFlush(link);
  }

  public CustomerEntity createCustomer(long g, CustomerDTO in) {
    garages.lockOrThrow(g);
    require(!Boolean.TRUE.equals(in.deleted()), "New customer cannot be deleted");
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
    var byMake = vehicles.findVehicleCatalog().stream().collect(Collectors.groupingBy(
        VehicleRepository.CatalogRow::getMakeId, LinkedHashMap::new, Collectors.toList()));
    var makes = byMake.values().stream().map(rows -> {
      var make = rows.get(0);
      var models = rows.stream().filter(row -> row.getModelId() != null)
          .map(row -> new VehicleCatalogDTO.Model(row.getModelId(), row.getModelName())).toList();
      String path = make.getIcon() == null ? null : "/vehicle-makes/" + make.getIcon();
      if (path != null && !new ClassPathResource("static" + path).exists()) path = null;
      return new VehicleCatalogDTO.Make(make.getMakeId(), make.getName(), path, List.of(make.getAliases()), models);
    }).toList();
    return new VehicleCatalogDTO(makes);
  }

  public PageDTO<VehicleDTO> vehicles(long g, String search, Long customerId, Boolean deleted, int p, int size) {
    if (customerId != null) customers.getOrThrow(g, customerId);
    String reg = TextUtils.normalizeReg(search);
    return toPage(vehicles.filter(g, Boolean.TRUE.equals(deleted), customerId, TextUtils.likePattern(search), reg == null ? null : "%" + reg + "%", pageable(p, size)), e -> vm.toDto(e, null));
  }

  public VehicleDTO vehicle(long g, long id) {
    var vehicle = vehicles.getOrThrow(g, id);
    var customers = links.findByGarageIdAndVehicleIdAndEndedAtIsNullOrderByIdAsc(g, id).stream()
      .filter(link -> visibleCustomer(g, link.getCustomerId()))
      .map(link -> new VehicleDTO.CustomerLink(link.getId(), link.getCustomerId(), link.getRelationship())).toList();
    return vm.toDto(vehicle, customers);
  }

  private boolean visibleCustomer(long g, long id) {
    return customers.findByGarageIdAndId(g, id).filter(c -> c.getDeletedAt() == null).isPresent();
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
        conflict(customer.getDeletedAt() == null, "Customer is deleted");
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
    active.values().stream().filter(link -> visibleCustomer(g, link.getCustomerId())).forEach(link -> link.setEndedAt(now));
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

  public void deleteCustomers(long g, List<Long> ids) {
    validateDeletionIds(ids);
    garages.lockOrThrow(g);
    var rows = customers.lockForDeletion(g, ids);
    validateDeletionTargets(ids, rows);
    var reasons = new HashMap<Long, String>();
    customers.idsWithRequests(g, ids).forEach(id -> reasons.put(id, "HAS_REQUESTS"));
    customers.idsWithJobs(g, ids).forEach(id -> reasons.putIfAbsent(id, "HAS_JOBS"));
    customers.idsWithEndedLinks(g, ids).forEach(id -> reasons.putIfAbsent(id, "HAS_LINK_HISTORY"));
    validateDeletionConflicts(reasons);
    Instant now = Instant.now();
    rows.forEach(row -> row.setDeletedAt(now));
  }

  public void deleteVehicles(long g, List<Long> ids) {
    validateDeletionIds(ids);
    garages.lockOrThrow(g);
    var rows = vehicles.lockForDeletion(g, ids);
    validateDeletionTargets(ids, rows);
    var reasons = new HashMap<Long, String>();
    vehicles.idsWithRequests(g, ids).forEach(id -> reasons.put(id, "HAS_REQUESTS"));
    vehicles.idsWithJobs(g, ids).forEach(id -> reasons.putIfAbsent(id, "HAS_JOBS"));
    vehicles.idsWithEndedLinks(g, ids).forEach(id -> reasons.putIfAbsent(id, "HAS_LINK_HISTORY"));
    validateDeletionConflicts(reasons);
    Instant now = Instant.now();
    rows.forEach(row -> row.setDeletedAt(now));
  }

  public void deleteServices(long g, List<Long> ids) {
    validateDeletionIds(ids);
    garages.lockOrThrow(g);
    var rows = catalog.lockForDeletion(g, ids);
    validateDeletionTargets(ids, rows);
    var reasons = new HashMap<Long, String>();
    for (var entry : rows) {
      if (entry.getOrigin() != ServiceOrigin.GARAGE_CUSTOM) reasons.put(entry.getId(), "INVALID_STATE");
    }
    catalog.referencedIds(g, ids).forEach(id -> reasons.putIfAbsent(id, "RESOURCE_IN_USE"));
    validateDeletionConflicts(reasons);
    Instant now = Instant.now();
    rows.forEach(row -> row.setDeletedAt(now));
  }
}
