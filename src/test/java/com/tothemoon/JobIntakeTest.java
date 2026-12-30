package com.tothemoon;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tothemoon.dto.common.ContactDTO;
import com.tothemoon.dto.job.CreateJobDTO;
import com.tothemoon.dto.quote.QuoteDTO.QuoteItemDTO;
import com.tothemoon.dto.service.ServiceDTO.ServiceSnapshot;
import com.tothemoon.entity.CustomerEntity;
import com.tothemoon.enums.ItemUnit;
import com.tothemoon.enums.PricingType;
import com.tothemoon.enums.ServiceCategory;
import com.tothemoon.enums.ServiceOrigin;
import com.tothemoon.mapper.JobMapper;
import com.tothemoon.mapper.SnapshotMapper;
import com.tothemoon.enums.ContactChannel;
import com.tothemoon.mapper.CustomerMapper;
import java.time.Instant;
import junit.framework.TestCase;

public class JobIntakeTest extends TestCase {
  public void testJobCopiesAcceptedPriceAndPreservesCatalogueSnapshot() {
    var service = new ServiceSnapshot(1, Instant.EPOCH, "Inspection", ServiceCategory.INSPECTION, PricingType.FIXED,
        30, 9L, null, ServiceOrigin.GARAGE_CUSTOM, 6500L, 2300, ItemUnit.JOB, 0, true, true, true);
    var accepted = new QuoteItemDTO(10L, 9L, 11070L, 11070L, 2070L, "Inspection",
        100, 2300, ItemUnit.JOB, false, null, service);
    var item = new JobMapper(new SnapshotMapper()).fromPublishedItem(1L, 3L, accepted, 0);
    assertEquals(accepted.id(), item.getQuoteItemId());
    assertEquals(accepted.serviceId(), item.getServiceId());
    assertEquals(accepted.unitPriceCents(), item.getUnitPriceCents());
    assertEquals(accepted.vatRateBp(), item.getVatRateBp());
    assertEquals(accepted.unit(), item.getUnit());
    assertEquals(accepted.quantityHundredths(), item.getQuantityHundredths());
    assertEquals(service, SnapshotMapper.toServiceDto(item.getServiceSnapshot()));
  }

  public void testContactPatchKeepsUnchangedFieldsAndPreviousSnapshot() {
    var mapper = new CustomerMapper();
    var customer = new CustomerEntity();
    customer.setName("Original");
    customer.setEmail("first@example.org");
    customer.setPhone("+353871234567");
    customer.setPreferredContact(ContactChannel.PHONE);
    customer.setInternalNote("Private");
    var previous = mapper.toSnapshot(customer, Instant.EPOCH);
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
