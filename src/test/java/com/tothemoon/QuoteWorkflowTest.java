package com.tothemoon;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tothemoon.dto.quote.QuoteActionDTO;
import com.tothemoon.dto.quote.QuoteDTO;
import com.tothemoon.entity.*;
import com.tothemoon.enums.*;
import com.tothemoon.mapper.QuoteMapper;
import com.tothemoon.repository.*;
import com.tothemoon.service.RequestQuoteService;
import junit.framework.TestCase;
import org.springframework.web.server.ResponseStatusException;

import java.lang.reflect.Proxy;
import java.time.Instant;
import java.util.*;

public class QuoteWorkflowTest extends TestCase {
  private final GarageEntity garage = new GarageEntity();
  private final List<String> versions = new ArrayList<>();
  private boolean creating;
  private QuoteEntity created;
  private final RequestEntity request = new RequestEntity();
  private final QuoteEntity quote = new QuoteEntity();
  private final List<QuoteItemEntity> lines = new ArrayList<>();
  private RequestQuoteService service;
  private final List<QuoteEntity> deletionRows = new ArrayList<>();
  private QuoteDTO edit;
  private final Instant from = Instant.parse("2026-03-29T00:00:00Z");
  private final Instant before = Instant.parse("2026-03-29T23:00:00Z");

  public void testCreationWindowBeforePagination() {
    service.requests(1, null, null, null, null, from, before, 0, 15);
    service.quotes(1, null, null, from, before, 0, 15);
    try {
      service.requests(1, null, null, null, null, before, from, 0, 15);
      fail("Reversed range");
    } catch (ResponseStatusException e) { assertEquals(400, e.getStatusCode().value()); }
    try {
      service.quotes(1, null, null, from, from, 0, 15);
      fail("Empty range");
    } catch (ResponseStatusException e) { assertEquals(400, e.getStatusCode().value()); }
  }

  private <T> T repository(Class<T> type) {
    return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
      (proxy, method, args) -> switch (method.getName()) {
        case "filter" -> {
          assertEquals(from, args[args.length - 3]);
          assertEquals(before, args[args.length - 2]);
          yield org.springframework.data.domain.Page.empty((org.springframework.data.domain.Pageable) args[args.length - 1]);
        }
        case "lockOrThrow" -> garage;
        case "findForUpdate" -> Optional.of(type == RequestRepository.class ? request : (created == null ? quote : created));
        case "idsWithRevisions" -> versions.isEmpty() ? List.of() : List.of(3L);
        case "appendRevision" -> {
          versions.add((String) args[2]);
          yield 1;
        }
        case "revision" -> {
          int revision = (int) args[2];
          if (revision < 1 || revision > versions.size()) yield Optional.empty();
          yield Optional.of(versions.get(revision - 1));
        }
        case "findGarageIdByPublicTokenHash" -> Optional.of(1L);
        case "findByPublicTokenHash" -> Optional.of(quote);
        case "lockForDeletion" -> {
          assertEquals(1L, args[0]);
          yield type == RequestRepository.class ? List.of(request) : deletionRows;
        }
        case "findByGarageIdAndRequestIdIn" -> deletionRows;
        case "idsWithJobs", "idsWithJobItems" -> List.of();
        case "getOrThrow" -> type == RequestRepository.class ? request : (created == null ? quote : created);
        case "findByGarageIdAndRequestId" -> creating ? Optional.empty() : Optional.of(quote);
        case "existsByGarageIdAndRequestId" -> false;
        case "findByGarageIdAndQuoteIdOrderBySortOrderAscIdAsc" -> lines.stream().filter(line -> line.getDeletedAt() == null).toList();
        case "saveAndFlush" -> {
          if (args[0] instanceof QuoteEntity saved) {
            assertNotNull(saved.getGarageSnapshot());
            assertNotNull(saved.getCustomerSnapshot());
            assertNotNull(saved.getVehicleSnapshot());
            saved.setId(3L);
            created = saved;
          } else {
            var line = (QuoteItemEntity) args[0];
            line.setId(10L + lines.size());
            lines.add(line);
          }
          yield args[0];
        }
        default -> throw new AssertionError(method);
      }));
  }

  protected void setUp() throws Exception {
    garage.setId(1L);
    garage.setActive(true);
    garage.setCurrency("EUR");
    garage.setAddressLine1("Original");
    request.setCustomerSnapshot(new HashMap<>(Map.of("name", "Customer")));
    request.setVehicleSnapshot(new HashMap<>(Map.of("make", "Car")));
    quote.setGarageSnapshot(Map.of("address_line1", "Original"));
    quote.setCustomerSnapshot(Map.of("name", "Customer"));
    quote.setVehicleSnapshot(Map.of("make", "Car"));
    quote.setCurrency("EUR");
    request.setId(2L);
    request.setStatus(RequestStatus.AWAITING_CUSTOMER);
    quote.setGarageId(1L);
    quote.setRequestId(2L);
    quote.setId(3L);
    quote.setQuoteNumber("Q-3");
    quote.setStatus(QuoteStatus.PUBLISHED);
    quote.setPublicTokenHash("old");
    var original = new QuoteItemEntity();
    original.setId(10L);
    lines.add(original);
    var mapper = new ObjectMapper().findAndRegisterModules();
    service = serviceFor("https://garage.example");
    edit = mapper.readValue("""
      {"items":[{"description":"Brake discs","unitPriceCents":6150,"quantityHundredths":200,
      "unit":"JOB","vatRateBp":2300}],"validUntil":"%s"}
      """.formatted(Instant.now().plusSeconds(3600)), QuoteDTO.class);
  }

  private RequestQuoteService serviceFor(String origin) {
    return new RequestQuoteService(repository(GarageRepository.class), repository(RequestRepository.class),
      null, repository(QuoteRepository.class), repository(QuoteItemRepository.class),
      repository(JobRepository.class), null, null, new QuoteMapper(), new ObjectMapper(), origin);
  }

  public void testCreateCapturesBeforeInsertWithoutProfileIds() {
    creating = true;
    lines.clear();
    var draft = service.createQuote(1, 2, edit, false);
    request.getCustomerSnapshot().put("name", "Changed");
    request.getVehicleSnapshot().put("make", "Changed");
    garage.setAddressLine1("Changed");
    assertEquals(Integer.valueOf(0), draft.revision());
    assertEquals("Original", created.getGarageSnapshot().get("address_line1"));
    assertEquals("Customer", created.getCustomerSnapshot().get("name"));
    assertEquals("Car", created.getVehicleSnapshot().get("make"));
    assertTrue(versions.isEmpty());
    var published = service.action(1, 3, new QuoteActionDTO(QuoteAction.PUBLISH, null, null, null), "staff");
    assertEquals(draft.garage(), published.garage());
    assertEquals(draft.customer(), published.customer());
    assertEquals(draft.vehicle(), published.vehicle());
    assertEquals(draft.pricing(), service.quote(1, 3, 1).pricing());
  }

  public void testEditingAndRepublishingRetainsOriginalHistory() {
    var first = service.updateQuote(1, 3, edit, true);
    var publish = new QuoteActionDTO(QuoteAction.PUBLISH, null, null, null);
    service.action(1, 3, publish, "staff");
    service.action(1, 3, new QuoteActionDTO(QuoteAction.REISSUE_LINK, null, null, null), "staff");
    assertEquals(1, versions.size());
    assertFalse(versions.get(0).contains("share_url"));
    garage.setAddressLine1("Changed");
    var draft = service.updateQuote(1, 3, first, false);
    service.updateQuote(1, 3, draft, false);
    assertEquals(1, versions.size());
    assertEquals(2, lines.size());
    assertEquals(first.items().get(0).id(), draft.items().get(0).id());
    var second = service.action(1, 3, publish, "staff");
    assertEquals(Integer.valueOf(2), second.revision());
    assertEquals("Original", second.garage().addressLine1());
    assertEquals(service.quote(1, 3, 1).pricing(), service.quote(1, 3, 2).pricing());
    lines.get(1).setDescription("Changed after publishing");
    var token = second.shareUrl().substring(second.shareUrl().lastIndexOf('/') + 1);
    assertEquals("Brake discs", service.publicQuote(token, null).items().get(0).description());
    assertEquals(first.items(), service.quote(1, 3, 1).items());
  }

  public void testExplicitRevisionAlwaysReadsPublishedSnapshot() {
    var published = service.updateQuote(1, 3, edit, true);
    service.updateQuote(1, 3, published, false);
    quote.setCustomerNote("Unpublished changes");
    var current = service.quote(1, 3, null);
    assertEquals(QuoteStatus.DRAFT, current.status());
    assertEquals("Unpublished changes", current.customerNote());
    var history = service.quote(1, 3, 1);
    assertEquals(current.revision(), history.revision());
    assertEquals(QuoteStatus.PUBLISHED, history.status());
    assertEquals(published.customerNote(), history.customerNote());
    assertEquals(published.publishedAt(), history.publishedAt());
    assertEquals(published.items(), history.items());
    assertNull(history.shareUrl());
    assertNull(history.decisionNote());
    for (int revision : List.of(-1, 0, 2)) {
      try {
        service.quote(1, 3, revision);
        fail("Invalid or missing revision");
      } catch (ResponseStatusException expected) {
        assertEquals(revision <= 0 ? 400 : 404, expected.getStatusCode().value());
      }
    }
  }

  public void testPriceDecreaseAndLinkRotation() throws Exception {
    var first = service.updateQuote(1, 3, edit, true);
    var mapper = new ObjectMapper().findAndRegisterModules();
    var adjusted = mapper.readValue("""
      {"items":[{"id":%d,"description":"Brake discs","unitPriceCents":5150,"quantityHundredths":200,
      "unit":"JOB","vatRateBp":2300}],"validUntil":"%s"}
      """.formatted(first.items().get(0).id(), edit.validUntil()), QuoteDTO.class);
    service.updateQuote(1, 3, adjusted, true);
    assertEquals(Long.valueOf(10300), service.quote(1, 3, 2).pricing().totalCents());
    assertEquals(Long.valueOf(12300), service.quote(1, 3, 1).pricing().totalCents());
    try {
      service.publicQuote(first.shareUrl().substring(first.shareUrl().lastIndexOf('/') + 1), true);
      fail();
    } catch (ResponseStatusException expected) { assertEquals(404, expected.getStatusCode().value()); }
    assertEquals(QuoteStatus.PUBLISHED, quote.getStatus());
  }

  public void testCatalogSnapshotSurvivesPublicationAndJobCopy() throws Exception {
    var existing = lines.get(0);
    existing.setServiceId(9L);
    var catalogService = new GarageServiceEntity();
    catalogService.setName("Original service");
    catalogService.setCategory(ServiceCategory.BRAKES);
    catalogService.setPricingType(PricingType.FIXED);
    existing.capture(catalogService);
    var json = new ObjectMapper().findAndRegisterModules();
    var input = json.readValue("""
      {"items":[{"id":10,"serviceId":9,"unit":"JOB","quantityHundredths":100,
       "description":"Pads","unitPriceCents":5000,"vatRateBp":2300}],"validUntil":"%s"}
      """.formatted(edit.validUntil()), QuoteDTO.class);
    var result = service.updateQuote(1, 3, input, true);
    var wire = json.valueToTree(result);
    assertEquals("FIXED", wire.at("/items/0/serviceSnapshot/pricingType").asText());
    assertFalse(wire.at("/items/0").has("serviceName"));
    var storage = json.readTree(versions.get(0));
    assertEquals("BRAKES", storage.at("/items/0/service_snapshot/category").asText());
    assertTrue(storage.at("/items/0/service_snapshot/estimated_minutes").isNull());
    catalogService.setCategory(ServiceCategory.OTHER);
    var historical = service.quote(1, 3, 1).items().get(0);
    var copied = QuoteMapper.serviceSnapshot(historical);
    assertEquals(existing.getServiceSnapshot(), copied);
    var jobItem = new JobItemEntity();
    jobItem.setServiceSnapshot(copied);
    var jobMapper = new com.tothemoon.mapper.JobMapper(new com.tothemoon.mapper.SnapshotMapper());
    var amounts = com.tothemoon.util.PricingCalculator.line(5000L, 100, 2300);
    assertEquals(historical.serviceSnapshot(), jobMapper.toItemDto(jobItem, amounts).serviceSnapshot());
  }

  public void testItemOwnershipAndCatalogSnapshot() throws Exception {
    var existing = lines.get(0);
    existing.setServiceId(9L);
    var catalogService = new GarageServiceEntity();
    catalogService.setName("Original service");
    catalogService.setCategory(ServiceCategory.BRAKES);
    existing.capture(catalogService);
    catalogService.setName("Renamed");
    existing.setUnit(ItemUnit.JOB);
    var mapper = new ObjectMapper().findAndRegisterModules();
    String line = """
      {"id":10,"serviceId":9,"serviceSnapshot":{"name":"Forged"},"unit":"JOB","quantityHundredths":100,
       "description":"Pads","unitPriceCents":5000,"vatRateBp":2300}
      """;
    var update = mapper.readValue("{\"items\":[" + line + "]}", QuoteDTO.class);
    assertNull(update.items().get(0).serviceSnapshot());
    var result = service.updateQuote(1, 3, update, false);
    assertEquals("Original service", result.items().get(0).serviceSnapshot().name());
    assertEquals(ServiceCategory.BRAKES, result.items().get(0).serviceSnapshot().category());
    assertEquals(1, lines.size());
    try {
      service.updateQuote(1, 3, mapper.readValue("{\"items\":[" + line + "," + line + "]}", QuoteDTO.class), false);
      fail();
    } catch (ResponseStatusException expected) { assertEquals(400, expected.getStatusCode().value()); }
    existing.setDeletedAt(Instant.now());
    try {
      service.updateQuote(1, 3, update, false);
      fail();
    } catch (ResponseStatusException expected) { assertEquals(404, expected.getStatusCode().value()); }
  }

  public void testRequestItemIdIsReadOnly() throws Exception {
    var json = new ObjectMapper().findAndRegisterModules();
    var input = json.readValue("""
        {"id":999,"serviceId":7,"description":"Inspection"}
        """, com.tothemoon.dto.request.RequestDTO.RequestItemDTO.class);
    assertNull(input.id());
    var mapper = new com.tothemoon.mapper.RequestMapper(new com.tothemoon.mapper.SnapshotMapper());
    var line = mapper.fromItemInput(1L, 2L, input, input.description(), 0);
    assertNull(line.getId());
    line.setId(42L);
    var response = json.valueToTree(mapper.toItemDto(line, null));
    assertEquals(42L, response.path("id").asLong());
    assertEquals(7L, response.path("serviceId").asLong());
  }

  public void testRequestCatalogAttributesAreHistorical() {
    var line = new RequestItemEntity();
    line.setId(125L);
    var catalogService = new GarageServiceEntity();
    catalogService.setName("Original");
    catalogService.setPricingType(PricingType.FIXED);
    catalogService.setCategory(ServiceCategory.BRAKES);
    catalogService.setUnit(ItemUnit.JOB);
    catalogService.setEstimatedMinutes(50);
    line.capture(catalogService);
    catalogService.setEstimatedMinutes(90);
    var mapper = new com.tothemoon.mapper.RequestMapper(new com.tothemoon.mapper.SnapshotMapper());
    var item = mapper.toItemDto(line, 2300);
    assertEquals(Long.valueOf(125), item.id());
    assertEquals("Original", item.serviceSnapshot().name());
    assertEquals(PricingType.FIXED, item.serviceSnapshot().pricingType());
    assertEquals(ServiceCategory.BRAKES, item.serviceSnapshot().category());
    assertEquals(ItemUnit.JOB, item.unit());
    assertEquals(Integer.valueOf(50), item.serviceSnapshot().estimatedMinutes());
  }

  public void testVersionBlocksDeletionEvenWithoutTimestamps() {
    versions.add("present");
    quote.setStatus(QuoteStatus.DRAFT);
    deletionRows.add(quote);
    request.setStatus(RequestStatus.PENDING);
    try {
      service.deleteRequests(1, List.of(2L));
      fail();
    } catch (com.tothemoon.service.BusinessConflict expected) {
      assertNull(request.getDeletedAt());
    }
    try {
      service.deleteQuotes(1, List.of(3L));
      fail();
    } catch (com.tothemoon.service.BusinessConflict expected) {
      assertNull(quote.getDeletedAt());
    }
  }

  public void testPublishWithoutPortalAndRecordPhoneDecision() {
    for (String origin : List.of("", "http://localhost:8080", "https://")) {
      service = serviceFor(origin);
      var result = service.updateQuote(1, 3, edit, true);
      assertEquals(QuoteStatus.PUBLISHED, result.status());
      assertNull(result.shareUrl());
      assertNull(quote.getPublicTokenHash());
      try {
        service.action(1, 3, new QuoteActionDTO(QuoteAction.REISSUE_LINK, null, null, null), "staff");
        fail();
      } catch (ResponseStatusException e) { assertEquals(409, e.getStatusCode().value()); }
    }
    var accept = new QuoteActionDTO(QuoteAction.ACCEPT, ContactChannel.PHONE, null, "Confirmed by phone");
    assertEquals(QuoteStatus.ACCEPTED, service.action(1, 3, accept, "staff").status());
  }

  public void testServerOwnsPricingAndStoredSnapshot() throws Exception {
    var json = new ObjectMapper().findAndRegisterModules();
    var input = json.readValue("""
      {"pricing":{"totalCents":1},"items":[
        {"description":"Service","unit":"JOB","quantityHundredths":100,"unitPriceCents":12300,
         "vatRateBp":2300,"lineTotalCents":1,"lineVatCents":1},
        {"description":"Part","unit":"ITEM","quantityHundredths":100,"unitPriceCents":11350,"vatRateBp":1350}
      ]}
      """, QuoteDTO.class);
    assertNull(input.pricing());
    assertNull(input.items().get(0).lineVatCents());
    var saved = service.updateQuote(1, 3, input, false);
    assertEquals(Long.valueOf(23650), quote.getTotalCents());
    assertEquals(Long.valueOf(3650), saved.pricing().vatTotalCents());
    assertEquals(2, saved.pricing().vatBreakdown().size());
    var dto = json.valueToTree(saved);
    assertEquals(23650L, dto.at("/pricing/totalCents").asLong());
    assertFalse(dto.has("totalCents"));
    assertEquals(1350L, dto.at("/items/1/lineVatCents").asLong());
    assertEquals(saved.pricing(), service.quote(1, 3, null).pricing());
  }

  public void testRepriceAndPublish() {
    var result = service.updateQuote(1, 3, edit, true);
    assertEquals("Q-3", result.quoteNumber());
    assertNotNull(lines.get(0).getDeletedAt());
    assertNotNull(result.firstPublishedAt());
    assertNotNull(quote.getGarageSnapshot());
    assertEquals(1, result.items().size());
    assertEquals(12300L, result.pricing().totalCents().longValue());
    assertEquals(2300L, result.pricing().vatTotalCents().longValue());
    assertEquals(Long.valueOf(2300), result.items().get(0).lineVatCents());
    assertEquals(2300, result.pricing().vatBreakdown().get(0).vatRateBp());
    assertNotNull(result.shareUrl());
    assertFalse("old".equals(quote.getPublicTokenHash()));
    assertEquals(QuoteStatus.PUBLISHED, result.status());
  }

  public void testReviseDeclinedQuote() {
    quote.setStatus(QuoteStatus.DECLINED);
    quote.setDeclinedAt(Instant.now());
    var result = service.updateQuote(1, 3, edit, false);
    assertNull(result.declinedAt());
    assertNull(quote.getPublicTokenHash());
    assertEquals(QuoteStatus.DRAFT, result.status());
    assertEquals(RequestStatus.PENDING, request.getStatus());
  }

  public void testDuplicateAndAcceptedQuoteAreProtected() {
    try {
      service.createQuote(1, 2, edit, true);
      fail();
    } catch (ResponseStatusException e) { assertEquals(409, e.getStatusCode().value()); }
    quote.setStatus(QuoteStatus.ACCEPTED);
    try {
      service.updateQuote(1, 3, edit, true);
      fail();
    } catch (ResponseStatusException e) { assertEquals(409, e.getStatusCode().value()); }
  }

  public void testBatchChecksAllQuotesBeforeWriting() {
    var draft = new QuoteEntity();
    draft.setId(1L);
    deletionRows.add(draft);
    deletionRows.add(quote);
    quote.setFirstPublishedAt(from);
    quote.setStatus(QuoteStatus.DRAFT);
    try {
      service.deleteQuotes(1, List.of(3L, 1L));
      fail("A previously published draft blocks the entire batch");
    } catch (com.tothemoon.service.BusinessConflict ex) {
      assertEquals("DELETE_CONFLICT", ex.getBody().getProperties().get("code"));
      assertEquals(List.of(Map.of("id", 3L, "reason", "QUOTE_PUBLISHED")),
          ex.getBody().getProperties().get("conflicts"));
    }
    assertNull(draft.getDeletedAt());
    assertNull(quote.getDeletedAt());
  }

  public void testDraftDeletionOnlyMarksQuote() {
    quote.setStatus(QuoteStatus.DRAFT);
    deletionRows.add(quote);
    service.deleteQuotes(1, List.of(3L));
    assertNotNull(quote.getDeletedAt());
    assertEquals(QuoteStatus.DRAFT, quote.getStatus());
    assertNull(request.getDeletedAt());
    assertNull(lines.get(0).getDeletedAt());
  }

  public void testRequestDeletionPreservesLinkedDraft() {
    request.setStatus(RequestStatus.PENDING);
    quote.setStatus(QuoteStatus.DRAFT);
    deletionRows.add(quote);
    service.deleteRequests(1, List.of(2L));
    assertNotNull(request.getDeletedAt());
    assertEquals(RequestStatus.PENDING, request.getStatus());
    assertNull(quote.getDeletedAt());
    assertNull(lines.get(0).getDeletedAt());
  }
}
