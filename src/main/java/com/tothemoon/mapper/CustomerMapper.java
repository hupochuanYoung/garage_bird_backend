package com.tothemoon.mapper;

import com.tothemoon.dto.customer.CustomerDTO;
import com.tothemoon.dto.customer.CustomerInputDTO;
import com.tothemoon.dto.vehicle.CustomerVehicleDTO;
import com.tothemoon.entity.CustomerEntity;
import com.tothemoon.entity.CustomerVehicleEntity;
import com.tothemoon.util.TextUtils;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class CustomerMapper {
  public CustomerDTO toDto(CustomerEntity c, boolean detail) {
    return new CustomerDTO(c.getId(), c.getName(), c.getPhone(), c.getEmail(), detail ? c.getInternalNote() : null, c.getPreferredContact(), c.getArchivedAt());
  }

  public CustomerVehicleDTO toLinkDto(CustomerVehicleEntity l) {
    return new CustomerVehicleDTO(l.getCustomerId(), l.getVehicleId(), l.getRelationship());
  }

  public CustomerEntity fromCreate(Long garageId, CustomerInputDTO in) {
    CustomerEntity c = new CustomerEntity();
    c.setGarageId(garageId);
    c.setName(TextUtils.trimToNull(in.name()));
    c.setPhone(TextUtils.trimToNull(in.phone()));
    c.setEmail(TextUtils.trimToNull(in.email()));
    c.setPreferredContact(in.preferredContact());
    c.setInternalNote(TextUtils.trimToNull(in.internalNote()));
    return c;
  }

  public void applyUpdate(CustomerEntity c, CustomerInputDTO in) {
    c.setName(TextUtils.trimToNull(in.name()));
    c.setPhone(TextUtils.trimToNull(in.phone()));
    c.setEmail(TextUtils.trimToNull(in.email()));
    c.setPreferredContact(in.preferredContact());
    c.setInternalNote(TextUtils.trimToNull(in.internalNote()));
    if (Boolean.TRUE.equals(in.archived()) && c.getArchivedAt() == null) c.setArchivedAt(Instant.now());
    if (Boolean.FALSE.equals(in.archived())) c.setArchivedAt(null);
  }

  /**
   * Job-time contact snapshot (spec section 8). Excludes internal notes.
   */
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
