package com.tothemoon.mapper;

import com.tothemoon.dto.common.ContactDTO;
import com.tothemoon.dto.customer.CustomerDTO;
import com.tothemoon.entity.CustomerEntity;
import com.tothemoon.util.TextUtils;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class CustomerMapper {
  public CustomerDTO toDto(CustomerEntity customer, boolean detail) {
    return new CustomerDTO(customer.getId(), customer.getName(), customer.getPhone(), customer.getEmail(), detail ? customer.getInternalNote() : null, customer.getPreferredContact(), customer.getArchivedAt() != null, customer.getArchivedAt());
  }

  public CustomerEntity fromCreate(Long garageId, CustomerDTO in) {
    CustomerEntity customer = new CustomerEntity();
    customer.setGarageId(garageId);
    customer.setName(TextUtils.trimToNull(in.name()));
    customer.setPhone(TextUtils.trimToNull(in.phone()));
    customer.setEmail(TextUtils.trimToNull(in.email()));
    customer.setPreferredContact(in.preferredContact());
    customer.setInternalNote(TextUtils.trimToNull(in.internalNote()));
    return customer;
  }

  public void applyContactChanges(CustomerEntity customer, ContactDTO changes) {
    if (changes.name() != null) customer.setName(TextUtils.trimToNull(changes.name()));
    if (changes.phone() != null) customer.setPhone(TextUtils.trimToNull(changes.phone()));
    if (changes.email() != null) customer.setEmail(TextUtils.trimToNull(changes.email()));
  }

  public void applyUpdate(CustomerEntity customer, CustomerDTO in) {
    customer.setName(TextUtils.trimToNull(in.name()));
    customer.setPhone(TextUtils.trimToNull(in.phone()));
    customer.setEmail(TextUtils.trimToNull(in.email()));
    customer.setPreferredContact(in.preferredContact());
    customer.setInternalNote(TextUtils.trimToNull(in.internalNote()));
    // Client only signals archived/not; the timestamp is always server-generated.
    if (Boolean.TRUE.equals(in.archived()) && customer.getArchivedAt() == null) customer.setArchivedAt(Instant.now());
    if (Boolean.FALSE.equals(in.archived())) customer.setArchivedAt(null);
  }

  /**
   * Job-time contact snapshot (spec section 8). Excludes internal notes.
   */
  public Map<String, Object> toSnapshotJson(CustomerEntity customer, Instant snapshotAt) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("schema_version", 1);
    m.put("snapshot_at", snapshotAt.toString());
    m.put("id", customer.getId());
    m.put("name", customer.getName());
    m.put("phone", customer.getPhone());
    m.put("email", customer.getEmail());
    m.put("preferred_contact", customer.getPreferredContact() == null ? null : customer.getPreferredContact().name());
    return m;
  }
}
