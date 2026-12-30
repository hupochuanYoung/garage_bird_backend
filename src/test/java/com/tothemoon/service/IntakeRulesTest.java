package com.tothemoon.service;

import com.tothemoon.dto.customer.CustomerDTO;
import com.tothemoon.entity.*;
import com.tothemoon.enums.*;
import com.tothemoon.mapper.CustomerMapper;
import com.tothemoon.repository.*;
import junit.framework.TestCase;

import java.lang.reflect.Proxy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class IntakeRulesTest extends TestCase {
  private record CatalogRow(Long makeId, String name, Long modelId, String modelName)
      implements VehicleRepository.CatalogRow {
    public Long getMakeId() { return makeId; }
    public String getName() { return name; }
    public String getIcon() { return null; }
    public String[] getAliases() { return new String[0]; }
    public Long getModelId() { return modelId; }
    public String getModelName() { return modelName; }
  }

  private final List<CustomerEntity> candidates = new ArrayList<>();
  private final List<CustomerVehicleEntity> history = new ArrayList<>();

  private <T> T repository(Class<T> type) {
    return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
        (proxy, method, args) -> switch (method.getName()) {
          case "findVehicleCatalog" -> List.of(new CatalogRow(1L, "A", 9L, "First"),
              new CatalogRow(1L, "A", 7L, "Second"), new CatalogRow(2L, "B", null, null));
          case "lockOrThrow" -> new GarageEntity();
          case "candidates", "lockForDeletion" -> candidates;
          case "idsWithJobs", "idsWithRequests" -> List.of();
          case "idsWithEndedLinks" -> history.stream().map(CustomerVehicleEntity::getCustomerId).toList();
          case "findByGarageIdAndCustomerIdAndVehicleId" -> history;
          case "saveAndFlush" -> {
            history.add((CustomerVehicleEntity) args[0]);
            yield args[0];
          }
          default -> throw new AssertionError(method);
        }));
  }

  private ProfileService profiles() {
    return new ProfileService(repository(GarageRepository.class), repository(CustomerRepository.class), repository(VehicleRepository.class),
        repository(CustomerVehicleRepository.class), null, new CustomerMapper(), null, null);
  }

  public void testVehicleCatalogKeepsMakeAndModelIds() {
    var makes = profiles().vehicleCatalog().makes();
    assertEquals(2, makes.size());
    assertEquals(Long.valueOf(1), makes.get(0).id());
    assertEquals(Long.valueOf(9), makes.get(0).models().get(0).id());
    assertEquals(Long.valueOf(7), makes.get(0).models().get(1).id());
    assertEquals("Second", makes.get(0).models().get(1).name());
    assertEquals(Long.valueOf(2), makes.get(1).id());
    assertTrue(makes.get(1).models().isEmpty());
  }

  public void testExactMatchOnlyFillsMissingContactFields() {
    CustomerEntity customer = new CustomerEntity();
    customer.setId(5L);
    customer.setName("Mary Murphy");
    customer.setPhone("087-1234567");
    candidates.add(customer);
    var input = new CustomerDTO(null, " mary  MURPHY ", "871234567", "mary@example.org",
        null, null, null, null);
    assertSame(customer, profiles().resolveCustomer(1, input, false));
    assertEquals("Mary Murphy", customer.getName());
    assertEquals("087-1234567", customer.getPhone());
    assertEquals("mary@example.org", customer.getEmail());
    CustomerEntity other = new CustomerEntity();
    other.setId(6L);
    candidates.add(other);
    try {
      profiles().resolveCustomer(1, input, false);
      fail("Ambiguous contacts require confirmation");
    } catch (BusinessConflict expected) {
      assertEquals("CUSTOMER_MATCH_REQUIRED", expected.getBody().getProperties().get("code"));
    }
  }

  public void testRelinkRequiresConfirmationAndPreservesHistory() {
    ProfileService service = profiles();
    service.linkForIntake(1, 2, 3, false, null);
    assertTrue(history.isEmpty());
    service.linkForIntake(1, 2, 3, null, null);
    assertEquals(VehicleRelationship.UNKNOWN, history.get(0).getRelationship());
    history.get(0).setEndedAt(Instant.EPOCH);
    service.linkForIntake(1, 2, 3, null, null);
    assertEquals(1, history.size());
    service.linkForIntake(1, 2, 3, true, VehicleRelationship.DRIVER);
    service.linkForIntake(1, 2, 3, false, null);
    assertEquals(2, history.size());
    assertEquals(Instant.EPOCH, history.get(0).getEndedAt());
    assertEquals(VehicleRelationship.DRIVER, history.get(1).getRelationship());
  }

  public void testServiceSnapshotAndDeletionAreIndependentOfBusinessStatus() {
    var service = new GarageServiceEntity();
    service.setName("Full Service");
    service.setCategory(ServiceCategory.SERVICING);
    service.setEstimatedMinutes(90);
    var line = new JobItemEntity();
    line.capture(service);
    service.setName("Renamed");
    service.setCategory(ServiceCategory.OTHER);
    line.setDeletedAt(Instant.EPOCH);
    assertEquals(JobItemStatus.PENDING, line.getStatus());
    assertEquals("Full Service", line.getServiceSnapshot().get("name"));
    assertEquals("SERVICING", line.getServiceSnapshot().get("category"));
    assertEquals(Integer.valueOf(90), line.getServiceSnapshot().get("estimated_minutes"));
    line.setDeletedAt(null);
    line.setStatus(JobItemStatus.CANCELLED);
    assertNull(line.getDeletedAt());
  }

  public void testEndedRelationshipBlocksWholeCustomerBatch() {
    var first = new CustomerEntity();
    first.setId(1L);
    var second = new CustomerEntity();
    second.setId(2L);
    candidates.addAll(List.of(first, second));
    var link = new CustomerVehicleEntity();
    link.setCustomerId(2L);
    link.setEndedAt(Instant.EPOCH);
    history.add(link);
    try {
      profiles().deleteCustomers(7, List.of(1L, 2L));
      fail("Ended links must be retained");
    } catch (BusinessConflict ex) {
      assertEquals("DELETE_CONFLICT", ex.getBody().getProperties().get("code"));
    }
    assertNull(first.getDeletedAt());
    assertNull(second.getDeletedAt());
  }
}
