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
        case "lockOrThrow" -> new GarageEntity();
        case "lockForDeletion" -> {
          assertEquals(1L, args[0]);
          yield type == RequestRepository.class ? List.of(request) : deletionRows;
        }
        case "findByGarageIdAndRequestIdIn" -> deletionRows;
        case "idsWithJobs", "idsWithJobItems" -> List.of();
        case "getOrThrow" -> type == RequestRepository.class ? request : quote;
        case "findByGarageIdAndRequestId" -> Optional.of(quote);
        case "existsByGarageIdAndRequestId" -> false;
        case "findByGarageIdAndQuoteIdOrderBySortOrderAscIdAsc" -> lines.stream().filter(line -> line.getDeletedAt() == null).toList();
        case "preservePublished" -> 1;
        case "saveAndFlush" -> { lines.add((QuoteItemEntity) args[0]); yield args[0]; }
        default -> throw new AssertionError(method);
      }));
  }

  protected void setUp() throws Exception {
    request.setId(2L);
    request.setStatus(RequestStatus.AWAITING_CUSTOMER);
    quote.setGarageId(1L);
    quote.setRequestId(2L);
    quote.setId(3L);
    quote.setQuoteNumber("Q-3");
    quote.setStatus(QuoteStatus.PUBLISHED);
    quote.setPublicTokenHash("old");
    lines.add(new QuoteItemEntity());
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
    assertEquals(saved.pricing(), service.quote(1, 3).pricing());
  }

  public void testRepriceAndPublish() {
    var result = service.updateQuote(1, 3, edit, true);
    assertEquals("Q-3", result.quoteNumber());
    assertNotNull(lines.get(0).getDeletedAt());
    assertNotNull(result.firstPublishedAt());
    assertNotNull(quote.getGarageSnapshotJson());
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
