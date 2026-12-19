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
  private QuoteDTO edit;

  private <T> T repository(Class<T> type) {
    return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
      (proxy, method, args) -> switch (method.getName()) {
        case "lockOrThrow" -> new GarageEntity();
        case "getOrThrow" -> type == RequestRepository.class ? request : quote;
        case "findByGarageIdAndRequestId" -> Optional.of(quote);
        case "existsByGarageIdAndRequestId" -> false;
        case "findByGarageIdAndQuoteIdOrderBySortOrderAscIdAsc" -> List.copyOf(lines);
        case "deleteAllAndFlush" -> { lines.clear(); yield null; }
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

  public void testRepriceAndPublish() {
    var result = service.updateQuote(1, 3, edit, true);
    assertEquals("Q-3", result.quoteNumber());
    assertEquals(1, result.items().size());
    assertEquals(12300L, result.totalCents().longValue());
    assertEquals(2300L, result.vatTotalCents().longValue());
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
}
