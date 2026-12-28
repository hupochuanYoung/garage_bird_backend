package com.tothemoon;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tothemoon.dto.common.ContactDTO;
import com.tothemoon.dto.job.CreateJobDTO;
import com.tothemoon.entity.CustomerEntity;
import com.tothemoon.enums.ContactChannel;
import com.tothemoon.mapper.CustomerMapper;
import java.time.Instant;
import junit.framework.TestCase;

public class JobIntakeTest extends TestCase {
  public void testContactPatchKeepsUnchangedFieldsAndPreviousSnapshot() {
    var mapper = new CustomerMapper();
    var customer = new CustomerEntity();
    customer.setName("Original");
    customer.setEmail("first@example.org");
    customer.setPhone("+353871234567");
    customer.setPreferredContact(ContactChannel.PHONE);
    customer.setInternalNote("Private");
    var previous = mapper.toSnapshotJson(customer, Instant.EPOCH);
    mapper.applyContactChanges(customer, new ContactDTO(" Alex ", null, ""));
    assertEquals("Alex", customer.getName());
    assertNull(customer.getEmail());
    assertEquals("+353871234567", customer.getPhone());
    assertEquals("Private", customer.getInternalNote());
    assertEquals(ContactChannel.PHONE, customer.getPreferredContact());
    assertEquals("Original", previous.get("name"));
    assertEquals("first@example.org", previous.get("email"));
    assertFalse(previous.containsKey("internal_note"));
  }

  public void testContactPatchRejectsProfileAdministrationFields() throws Exception {
    ObjectMapper json = new ObjectMapper();
    for (String field : new String[]{"id", "deleted", "deletedAt", "archived", "internalNote", "preferredContact"}) {
      try {
        json.readValue("{\"customerId\":1,\"customerChanges\":{\"" + field + "\":true}}", CreateJobDTO.class);
        fail("Unexpected writable field: " + field);
      } catch (com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException expected) {
        assertEquals(field, expected.getPropertyName());
      }
    }
  }
}
