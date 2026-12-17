package com.tothemoon.mapper;

import com.tothemoon.dto.*;
import com.tothemoon.entity.CustomerEntity;
import com.tothemoon.entity.CustomerVehicleEntity;
import com.tothemoon.util.TextUtils;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class CustomerMapper {

  public CustomerSummaryDTO toSummary(CustomerEntity c) {
    return new CustomerSummaryDTO(
        c.getId(), c.getName(), c.getPhone(), c.getEmail(), c.getPreferredContact());
  }

  public CustomerDetailDTO toDetail(CustomerEntity c, List<VehicleSummaryDTO> vehicles) {
    return new CustomerDetailDTO(
        c.getId(),
        c.getName(),
        c.getPhone(),
        c.getEmail(),
        c.getPreferredContact(),
        c.getServiceSmsEnabled(),
        c.getInternalNote(),
        vehicles);
  }

  public CustomerVehicleDTO toLinkDto(CustomerVehicleEntity l) {
    return new CustomerVehicleDTO(
        l.getId(),
        l.getCustomerId(),
        l.getVehicleId(),
        l.getRelationship(),
        l.getNctReminderEnabled(),
        l.getServiceReminderEnabled());
  }

  public CustomerEntity fromCreate(Long garageId, CustomerInputDTO in) {
    CustomerEntity c = new CustomerEntity();
    c.setGarageId(garageId);
    c.setName(TextUtils.trimToNull(in.name()));
    c.setPhone(TextUtils.trimToNull(in.phone()));
    c.setEmail(TextUtils.trimToNull(in.email()));
    c.setPreferredContact(in.preferredContact());
    if (in.serviceSmsEnabled() != null) c.setServiceSmsEnabled(in.serviceSmsEnabled());
    c.setInternalNote(TextUtils.trimToNull(in.internalNote()));
    return c;
  }

  /** Marketing consent fields are intentionally not touched here; they need a dedicated audited operation. */
  public void applyUpdate(CustomerEntity c, CustomerInputDTO in) {
    c.setName(TextUtils.trimToNull(in.name()));
    c.setPhone(TextUtils.trimToNull(in.phone()));
    c.setEmail(TextUtils.trimToNull(in.email()));
    c.setPreferredContact(in.preferredContact());
    if (in.serviceSmsEnabled() != null) c.setServiceSmsEnabled(in.serviceSmsEnabled());
    c.setInternalNote(TextUtils.trimToNull(in.internalNote()));
  }

  /** Job-time contact snapshot (spec section 8). Excludes internal notes and marketing consent. */
  public Map<String, Object> toSnapshotJson(CustomerEntity c, Instant snapshotAt) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("schema_version", 1);
    m.put("snapshot_at", snapshotAt.toString());
    m.put("id", c.getId());
    m.put("name", c.getName());
    m.put("phone", c.getPhone());
    m.put("email", c.getEmail());
    m.put("preferred_contact", c.getPreferredContact() == null ? null : c.getPreferredContact().name());
    return m;
  }
}
