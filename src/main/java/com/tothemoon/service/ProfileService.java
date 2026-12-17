package com.tothemoon.service;

import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.customer.CustomerDTO;
import com.tothemoon.dto.customer.CustomerInputDTO;
import com.tothemoon.dto.service.ServiceDTO;
import com.tothemoon.dto.service.ServiceInputDTO;
import com.tothemoon.dto.vehicle.CustomerVehicleDTO;
import com.tothemoon.dto.vehicle.CustomerVehicleInputDTO;
import com.tothemoon.dto.vehicle.VehicleDTO;
import com.tothemoon.dto.vehicle.VehicleInputDTO;
import com.tothemoon.entity.CustomerEntity;
import com.tothemoon.entity.CustomerVehicleEntity;
import com.tothemoon.entity.GarageServiceEntity;
import com.tothemoon.entity.VehicleEntity;
import com.tothemoon.enums.PricingType;
import com.tothemoon.enums.ServiceCategory;
import com.tothemoon.mapper.CustomerMapper;
import com.tothemoon.mapper.ServiceCatalogMapper;
import com.tothemoon.mapper.VehicleMapper;
import com.tothemoon.util.TextUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

import static com.tothemoon.service.TenantData.conflict;
import static com.tothemoon.service.TenantData.require;

@Service
@Transactional
public class ProfileService {
  private final TenantData d;
  private final CustomerMapper cm;
  private final VehicleMapper vm;
  private final ServiceCatalogMapper sm;

  public ProfileService(TenantData d, CustomerMapper cm, VehicleMapper vm, ServiceCatalogMapper sm) {
    this.d = d;
    this.cm = cm;
    this.vm = vm;
    this.sm = sm;
  }

  public PageDTO<CustomerDTO> customers(long g, String search, Boolean archived, int p, int size) {
    String w = "";
    Map<String, Object> args = new HashMap<>();
    if (archived != null) w += archived ? " and e.archivedAt is not null" : " and e.archivedAt is null";
    if (TextUtils.trimToNull(search) != null) {
      w += " and (lower(e.name) like :q or e.phone like :q or lower(e.email) like :q)";
      args.put("q", "%" + search.toLowerCase(Locale.ROOT) + "%");
    }
    return d.page(CustomerEntity.class, g, w, args, " order by e.id", p, size, e -> cm.toDto(e, false));
  }

  public CustomerDTO customer(long g, long id) {
    return cm.toDto(d.find(CustomerEntity.class, g, id), true);
  }

  public CustomerEntity createCustomer(long g, CustomerInputDTO in) {
    d.garage(g, true);
    require(!Boolean.TRUE.equals(in.archived()), "New customer cannot be archived");
    require(TextUtils.trimToNull(in.name()) != null || TextUtils.trimToNull(in.phone()) != null || TextUtils.trimToNull(in.email()) != null, "Customer identity required");
    return d.insert(cm.fromCreate(g, in));
  }

  public CustomerDTO create(long g, CustomerInputDTO in) {
    return cm.toDto(createCustomer(g, in), true);
  }

  public CustomerDTO update(long g, long id, CustomerInputDTO in) {
    d.garage(g, true);
    CustomerEntity e = d.find(CustomerEntity.class, g, id);
    require(TextUtils.trimToNull(in.name()) != null || TextUtils.trimToNull(in.phone()) != null || TextUtils.trimToNull(in.email()) != null, "Customer identity required");
    cm.applyUpdate(e, in);
    return cm.toDto(e, true);
  }

  public PageDTO<VehicleDTO> vehicles(long g, String search, Long customerId, int p, int size) {
    String w = "";
    Map<String, Object> args = new HashMap<>();
    if (customerId != null) {
      d.find(CustomerEntity.class, g, customerId);
      w += " and exists (select l.id from CustomerVehicleEntity l where l.garageId=e.garageId and l.vehicleId=e.id and l.customerId=:customer and l.endedAt is null)";
      args.put("customer", customerId);
    }
    if (TextUtils.trimToNull(search) != null) {
      w += " and (lower(e.make) like :q or lower(e.model) like :q or lower(e.vin) like :q or e.regNumberNormalized like :reg)";
      args.put("q", "%" + search.toLowerCase(Locale.ROOT) + "%");
      args.put("reg", "%" + TextUtils.normalizeReg(search) + "%");
    }
    return d.page(VehicleEntity.class, g, w, args, " order by e.id", p, size, e -> vm.toDto(e, false));
  }

  public VehicleDTO vehicle(long g, long id) {
    return vm.toDto(d.find(VehicleEntity.class, g, id), true);
  }

  private void vehicleIdentity(VehicleEntity e) {
    require(e.getRegNumberNormalized() != null || e.getVin() != null || (e.getMake() != null && e.getModel() != null), "Minimal vehicle identity required");
    if (e.getRegNumberNormalized() != null)
      conflict(d.list(VehicleEntity.class, e.getGarageId(), " and e.regCountry=:country and e.regNumberNormalized=:reg", Map.of("country", e.getRegCountry(), "reg", e.getRegNumberNormalized()), "").stream().noneMatch(v -> !Objects.equals(e.getId(), v.getId())), "Vehicle registration already exists");
    if (e.getVin() != null)
      conflict(d.list(VehicleEntity.class, e.getGarageId(), " and e.vin=:vin", Map.of("vin", e.getVin()), "").stream().noneMatch(v -> !Objects.equals(e.getId(), v.getId())), "VIN already exists");
  }

  public VehicleEntity createVehicle(long g, VehicleInputDTO in) {
    d.garage(g, true);
    VehicleEntity e = vm.fromCreate(g, in);
    vehicleIdentity(e);
    return d.insert(e);
  }

  public VehicleDTO create(long g, VehicleInputDTO in) {
    return vm.toDto(createVehicle(g, in), true);
  }

  public VehicleDTO update(long g, long id, VehicleInputDTO in) {
    d.garage(g, true);
    VehicleEntity e = d.find(VehicleEntity.class, g, id);
    vm.applyUpdate(e, in);
    vehicleIdentity(e);
    return vm.toDto(e, true);
  }

  public List<CustomerVehicleDTO> links(long g, long vid) {
    d.find(VehicleEntity.class, g, vid);
    return d.list(CustomerVehicleEntity.class, g, " and e.vehicleId=:v and e.endedAt is null", Map.of("v", vid), " order by e.id").stream().map(cm::toLinkDto).toList();
  }

  public CustomerVehicleDTO link(long g, long vid, long cid, CustomerVehicleInputDTO in) {
    d.garage(g, true);
    d.find(VehicleEntity.class, g, vid);
    d.find(CustomerEntity.class, g, cid);
    CustomerVehicleEntity l = d.list(CustomerVehicleEntity.class, g, " and e.vehicleId=:v and e.customerId=:c and e.endedAt is null", Map.of("v", vid, "c", cid), "").stream().findFirst().orElse(null);
    if (l == null) {
      l = new CustomerVehicleEntity();
      l.setGarageId(g);
      l.setCustomerId(cid);
      l.setVehicleId(vid);
      l.setRelationship(in.relationship());
      d.insert(l);
    } else l.setRelationship(in.relationship());
    return cm.toLinkDto(l);
  }

  public void unlink(long g, long vid, long cid) {
    d.garage(g, true);
    d.find(VehicleEntity.class, g, vid);
    d.find(CustomerEntity.class, g, cid);
    d.list(CustomerVehicleEntity.class, g, " and e.vehicleId=:v and e.customerId=:c and e.endedAt is null", Map.of("v", vid, "c", cid), "").forEach(l -> l.setEndedAt(Instant.now()));
  }

  public List<ServiceDTO> services(long g, String search, ServiceCategory category, Boolean active) {
    String w = "";
    Map<String, Object> args = new HashMap<>();
    if (category != null) {
      w += " and e.category=:category";
      args.put("category", category);
    }
    if (active != null) {
      w += " and e.active=:active";
      args.put("active", active);
    }
    if (TextUtils.trimToNull(search) != null) {
      w += " and lower(e.name) like :q";
      args.put("q", "%" + search.toLowerCase(Locale.ROOT) + "%");
    }
    return d.list(GarageServiceEntity.class, g, w, args, " order by e.sortOrder,e.id").stream().map(sm::toDto).toList();
  }

  public ServiceDTO service(long g, long id) {
    return sm.toDto(d.find(GarageServiceEntity.class, g, id));
  }

  private void serviceValid(GarageServiceEntity e) {
    require(e.getName() != null && e.getPricingType() != null, "Name and pricing type required");
    require((e.getPricingType() != PricingType.FIXED && e.getPricingType() != PricingType.FROM) || e.getDefaultPriceCents() != null, "Price required");
    require(!Boolean.TRUE.equals(e.getBookableOnline()) || (Boolean.TRUE.equals(e.getActive()) && Boolean.TRUE.equals(e.getVisibleOnline())), "Bookable requires active and visible");
  }

  public ServiceDTO create(long g, ServiceInputDTO in) {
    d.garage(g, true);
    GarageServiceEntity e = sm.fromUpsert(g, in);
    serviceValid(e);
    return sm.toDto(d.insert(e));
  }

  public ServiceDTO update(long g, long id, ServiceInputDTO in) {
    d.garage(g, true);
    GarageServiceEntity e = d.find(GarageServiceEntity.class, g, id);
    sm.applyUpsert(e, in);
    serviceValid(e);
    return sm.toDto(e);
  }
}
