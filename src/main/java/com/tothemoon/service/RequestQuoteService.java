package com.tothemoon.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.portal.PublicQuoteDTO;
import com.tothemoon.dto.portal.PublicRequestReceiptDTO;
import com.tothemoon.dto.quote.QuoteActionDTO;
import com.tothemoon.dto.quote.QuoteDTO;
import com.tothemoon.dto.request.RequestDTO;
import com.tothemoon.dto.request.RequestUpdateDTO;
import com.tothemoon.entity.*;
import com.tothemoon.enums.*;
import com.tothemoon.mapper.QuoteMapper;
import com.tothemoon.mapper.RequestMapper;
import com.tothemoon.repository.*;
import com.tothemoon.util.PricingCalculator;
import com.tothemoon.util.Preconditions;
import com.tothemoon.util.TextUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

import static com.tothemoon.util.Preconditions.*;

@Service
@Transactional
public class RequestQuoteService {
  private final GarageRepository garages;
  private final RequestRepository requestRepo;
  private final RequestItemRepository requestItemRepo;
  private final QuoteRepository qr;
  private final QuoteItemRepository quoteItemRepo;
  private final JobRepository jobRepo;
  private final GarageServiceRepository catalog;
  private final RequestMapper rm;
  private final QuoteMapper qm;
  private final ObjectMapper snake;
  private final String portalOrigin;

  public RequestQuoteService(GarageRepository garages, RequestRepository requestRepo, RequestItemRepository requestItemRepo, QuoteRepository qr, QuoteItemRepository quoteItemRepo, JobRepository jobRepo, GarageServiceRepository catalog, RequestMapper rm, QuoteMapper qm, ObjectMapper om, @Value("${garagebird.portal-origin:}") String origin) {
    this.garages = garages;
    this.requestRepo = requestRepo;
    this.requestItemRepo = requestItemRepo;
    this.quoteItemRepo = quoteItemRepo;
    this.jobRepo = jobRepo;
    this.catalog = catalog;
    this.rm = rm;
    this.qm = qm;
    this.qr = qr;
    this.snake = om.copy().setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
    this.portalOrigin = trustedOrigin(origin);
  }

  private static String trustedOrigin(String value) {
    if (value == null || value.isBlank()) return null;
    try {
      var uri = java.net.URI.create(value.trim());
      if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
          || uri.getRawUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null
          || !uri.getRawPath().matches("/*") || uri.getPort() == 0 || uri.getPort() > 65535) return null;
      return "https://" + uri.getRawAuthority();
    } catch (IllegalArgumentException invalidOrigin) {
      return null;
    }
  }

  static String hash(String raw) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  private <T> Map<String, Object> snapshot(T dto) {
    Map<String, Object> m = snake.convertValue(dto, new TypeReference<LinkedHashMap<String, Object>>() {
    });
    m.put("schema_version", 1);
    m.put("snapshot_at", Instant.now().toString());
    return m;
  }

  private List<RequestItemEntity> requestItems(long g, long id) {
    return requestItemRepo.findByGarageIdAndRequestIdOrderBySortOrderAscIdAsc(g, id);
  }

  private List<QuoteItemEntity> quoteItems(long g, long id) {
    return quoteItemRepo.findByGarageIdAndQuoteIdOrderBySortOrderAscIdAsc(g, id);
  }

  private boolean hasJob(long g, long id) {
    return jobRepo.existsByGarageIdAndRequestId(g, id);
  }

  private RequestDTO requestDto(RequestEntity r, boolean detail) {
    var latest = qr.findByGarageIdAndRequestId(r.getGarageId(), r.getId()).orElse(null);
    boolean accepted = latest != null && latest.getStatus() == QuoteStatus.ACCEPTED;
    return rm.toDto(r, detail ? requestItems(r.getGarageId(), r.getId()) : List.of(), latest, accepted && !hasJob(r.getGarageId(), r.getId()), detail);
  }

  public RequestDTO getRequest(long g, long id) {
    return requestDto(requestRepo.getOrThrow(g, id), true);
  }

  public PageDTO<RequestDTO> requests(long g, String search, RequestType type, RequestStatus status, String display, int p, int size) {
    Pageable page = pageable(p, size);
    boolean awaitingBooking = "AWAITING_BOOKING".equals(display);
    // displayStatus narrows the status filter; contradicting filters match nothing.
    RequestStatus shown = awaitingBooking ? RequestStatus.AWAITING_CUSTOMER : null;
    if (display != null && !awaitingBooking) {
      try {
        shown = RequestStatus.valueOf(display);
      } catch (IllegalArgumentException ex) {
        require(false, "Unknown display status");
      }
    }
    if (shown != null && status != null && shown != status) return toPage(Page.<RequestEntity>empty(page), r -> requestDto(r, false));
    RequestStatus effective = shown != null ? shown : status;
    Boolean bookingFilter = shown == RequestStatus.AWAITING_CUSTOMER ? awaitingBooking : null;
    var rows = requestRepo.filter(g, type, effective, bookingFilter, QuoteStatus.ACCEPTED, TextUtils.likePattern(search), page);
    if (rows.isEmpty()) return toPage(rows, r -> requestDto(r, false));
    var ids = rows.getContent().stream().map(RequestEntity::getId).toList();
    var latest = new HashMap<Long, QuoteEntity>();
    var accepted = new HashSet<Long>();
    for (var quote : qr.findByGarageIdAndRequestIdIn(g, ids)) {
      latest.put(quote.getRequestId(), quote);
      if (quote.getStatus() == QuoteStatus.ACCEPTED) accepted.add(quote.getRequestId());
    }
    accepted.removeAll(jobRepo.convertedRequestIds(g, ids));
    return toPage(rows, r -> rm.toDto(r, List.of(), latest.get(r.getId()), accepted.contains(r.getId()), false));
  }

  public RequestDTO submit(long g, RequestDTO in, RequestSource source, boolean publicView) {
    GarageEntity garage = garages.lockOrThrow(g);
    require(publicView || source != null && source != RequestSource.WEBSITE, "Invalid staff source");
    if (publicView && !Boolean.TRUE.equals(garage.getActive())) throw missing();
    require(in.customer() != null && (TextUtils.trimToNull(in.customer().phone()) != null || TextUtils.trimToNull(in.customer().email()) != null), "Contact required");
    require(in.vehicle() != null, "Vehicle information required");
    require(in.type() != RequestType.BOOKING || in.preferredDate() != null && in.preferredBucket() != null, "Preferred booking date and bucket required");
    require(in.items() != null && !in.items().isEmpty() || TextUtils.trimToNull(in.customerNote()) != null, "Describe the work");
    RequestEntity r = new RequestEntity();
    r.setGarageId(g);
    r.setRequestNumber("R-" + UUID.randomUUID());
    r.setType(in.type());
    r.setSource(publicView ? RequestSource.WEBSITE : source);
    r.setStatus(RequestStatus.PENDING);
    r.setCustomerSnapshotJson(snapshot(in.customer()));
    r.setVehicleSnapshotJson(snapshot(in.vehicle()));
    r.setContactChannel(in.contactChannel());
    r.setPreferredDate(in.preferredDate());
    r.setPreferredBucket(in.preferredBucket());
    r.setCustomerNote(in.customerNote());
    requestRepo.saveAndFlush(r);
    int order = 0;
    for (var item : in.items() == null ? List.<RequestDTO.RequestItemDTO>of() : in.items()) {
      String desc = TextUtils.trimToNull(item.description());
      if (item.serviceId() != null) {
        var svc = catalog.getOrThrow(g, item.serviceId());
        if (publicView && (!Boolean.TRUE.equals(svc.getActive()) || !Boolean.TRUE.equals(svc.getVisibleOnline()) || in.type() == RequestType.BOOKING && !Boolean.TRUE.equals(svc.getBookableOnline())))
          throw missing();
        if (desc == null) desc = svc.getName();
      }
      require(desc != null, "Item description required");
      requestItemRepo.saveAndFlush(rm.fromItemInput(g, r.getId(), item, desc, order++));
    }
    return requestDto(r, true);
  }

  public PublicRequestReceiptDTO submitPublic(long g, RequestDTO in) {
    submit(g, in, RequestSource.WEBSITE, true);
    return new PublicRequestReceiptDTO(true, Instant.now());
  }

  public RequestDTO updateRequest(long g, long id, RequestUpdateDTO requestUpdateDTO) {
    garages.lockOrThrow(g);
    var r = requestRepo.getOrThrow(g, id);
    // null = unchanged; blank string clears the note
    if (requestUpdateDTO.internalNote() != null) r.setInternalNote(com.tothemoon.util.TextUtils.trimToNull(requestUpdateDTO.internalNote()));
    var target = requestUpdateDTO.status();
    var reason = requestUpdateDTO.closedReason();
    require((target == RequestStatus.CLOSED) == (reason != null), "Provide a reason only when closing");
    if (target == null) return requestDto(r, true);
    require(target == RequestStatus.CLOSED, "Request status is managed by the server");
    conflict(r.isOpen(), "Request closed or converted");
    qr.findByGarageIdAndRequestId(g, id).ifPresent(q -> {
      if (q.getStatus() == QuoteStatus.ACCEPTED) conflict(false, "Cancel accepted quote explicitly");
      if (q.getStatus() == QuoteStatus.PUBLISHED || q.getStatus() == QuoteStatus.DRAFT) {
        q.cancel(reason.name());
      }
    });
    r.close(reason);
    return requestDto(r, true);
  }

  private QuoteDTO quoteDto(QuoteEntity q, boolean detail, String url) {
    return qm.toDto(q, detail ? quoteItems(q.getGarageId(), q.getId()) : List.of(), detail, url);
  }

  public PageDTO<QuoteDTO> quotes(long g, Long requestId, QuoteStatus status, int p, int size) {
    Instant now = Instant.now();
    return toPage(qr.filter(g, requestId, status, QuoteStatus.PUBLISHED, QuoteStatus.EXPIRED, now, pageable(p, size)), q -> quoteDto(q, false, null));
  }

  public QuoteDTO quote(long g, long id) {
    return quoteDto(qr.getOrThrow(g, id), true, null);
  }

  private void setItems(QuoteEntity q, QuoteDTO in) {
    require(in.items() != null && !in.items().isEmpty(), "Quote items required");
    quoteItemRepo.deleteAllAndFlush(quoteItems(q.getGarageId(), q.getId()));
    long gross = 0, net = 0, vat = 0;
    int order = 0;
    for (var i : in.items()) {
      if (i.serviceId() != null) catalog.getOrThrow(q.getGarageId(), i.serviceId());
      var x = qm.fromItemInput(q.getGarageId(), q.getId(), i, order++);
      require(x.getDescription() != null, "Description required");
      var a = PricingCalculator.line(i.unitPriceCents(), i.quantityHundredths(), i.vatRateBp());
      gross = Math.addExact(gross, a.grossCents());
      net = Math.addExact(net, a.netCents());
      vat = Math.addExact(vat, a.vatCents());
      quoteItemRepo.saveAndFlush(x);
    }
    q.setSubtotalCents(net);
    q.setVatTotalCents(vat);
    q.setTotalCents(gross);
    q.setCustomerNote(in.customerNote());
    q.setValidUntil(in.validUntil());
  }

  public QuoteDTO createQuote(long g, long requestId, QuoteDTO in, boolean publish) {
    var garage = garages.lockOrThrow(g);
    var r = requestRepo.getOrThrow(g, requestId);
    conflict(r.isOpen(), "Request not open");
    conflict(qr.findByGarageIdAndRequestId(g, requestId).isEmpty(), "Request already has a quote; edit it instead");
    var q = new QuoteEntity();
    q.setGarageId(g);
    q.setRequestId(requestId);
    q.setQuoteNumber("Q-" + UUID.randomUUID());
    q.setCurrency(garage.getCurrency());
    qr.saveAndFlush(q);
    return saveQuote(r, q, in, publish);
  }

  public QuoteDTO updateQuote(long g, long id, QuoteDTO in, boolean publish) {
    garages.lockOrThrow(g);
    var q = qr.getOrThrow(g, id);
    var r = requestRepo.getOrThrow(g, q.getRequestId());
    conflict(r.isOpen() && !hasJob(g, r.getId()), "Request closed or converted");
    conflict(q.getStatus() != QuoteStatus.ACCEPTED, "Cancel the accepted quote before editing");
    q.resetDraft();
    return saveQuote(r, q, in, publish);
  }

  private QuoteDTO saveQuote(RequestEntity r, QuoteEntity q, QuoteDTO in, boolean publish) {
    setItems(q, in);
    if (!publish) r.setStatus(RequestStatus.PENDING);
    return quoteDto(q, true, publish ? publishQuote(r, q) : null);
  }

  private String publishQuote(RequestEntity r, QuoteEntity q) {
    conflict(r.isOpen() && q.getStatus() == QuoteStatus.DRAFT, "Only an open request's draft can be published");
    require(q.getValidUntil() != null && q.getValidUntil().isAfter(Instant.now())
      && !quoteItems(q.getGarageId(), q.getId()).isEmpty(), "Valid expiry and items required");
    q.setStatus(QuoteStatus.PUBLISHED);
    q.setPublishedAt(Instant.now());
    r.setStatus(RequestStatus.AWAITING_CUSTOMER);
    return portalOrigin == null ? null : link(q);
  }

  private String link(QuoteEntity q) {
    conflict(portalOrigin != null, "Sharing unavailable. Configure GARAGEBIRD_PORTAL_ORIGIN with an HTTPS origin.");
    byte[] b = new byte[32];
    new SecureRandom().nextBytes(b);
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    q.setPublicTokenHash(hash(token));
    q.setPublicTokenExpiresAt(q.getValidUntil());
    return portalOrigin + "/quotes/" + token;
  }

  private void decision(QuoteEntity q, boolean accept, String actor, ContactChannel channel, String note) {
    QuoteStatus target = accept ? QuoteStatus.ACCEPTED : QuoteStatus.DECLINED;
    if (q.getStatus() == target) return;
    conflict(q.getStatus() == QuoteStatus.PUBLISHED && q.getValidUntil() != null && q.getValidUntil().isAfter(Instant.now()), "Quote is not available for decision");
    q.setStatus(target);
    q.setDecisionActor(actor);
    q.setDecisionChannel(channel);
    q.setDecisionNote(note);
    if (accept) q.setAcceptedAt(Instant.now());
    else q.setDeclinedAt(Instant.now());
  }

  public QuoteDTO action(long g, long id, QuoteActionDTO in, String actor) {
    garages.lockOrThrow(g);
    var q = qr.getOrThrow(g, id);
    var r = requestRepo.getOrThrow(g, q.getRequestId());
    String url = null;
    switch (in.action()) {
      case PUBLISH -> {
        if (q.effectiveStatus() == QuoteStatus.PUBLISHED) return quoteDto(q, true, null);
        url = publishQuote(r, q);
      }
      case REISSUE_LINK -> {
        conflict(q.getStatus() == QuoteStatus.PUBLISHED && q.getValidUntil().isAfter(Instant.now()) && r.isOpen(), "Quote cannot be reissued");
        url = link(q);
      }
      case ACCEPT, DECLINE -> {
        require(in.contactChannel() != null && TextUtils.trimToNull(in.note()) != null, "Decision channel and evidence required");
        decision(q, in.action() == QuoteAction.ACCEPT, actor, in.contactChannel(), in.note());
      }
      case CANCEL -> {
        require(TextUtils.trimToNull(in.reason()) != null, "Cancel reason required");
        conflict(!hasJob(g, r.getId()) && (q.getStatus() == QuoteStatus.PUBLISHED || q.getStatus() == QuoteStatus.ACCEPTED || q.getStatus() == QuoteStatus.DRAFT), "Cannot cancel");
        q.cancel(in.reason());
      }
    }
    return quoteDto(q, true, url);
  }

  public PublicQuoteDTO publicQuote(String token, Boolean accept) {
    require(token != null && token.length() <= 128, "Invalid token");
    long garageId = qr.findGarageIdByPublicTokenHash(hash(token)).orElseThrow(Preconditions::missing);
    // Lock the garage first, then read the quote so the decision is made on its latest state.
    var garage = garages.lockOrThrow(garageId);
    var q = qr.findByPublicTokenHash(hash(token)).orElseThrow(Preconditions::missing);
    if (!Boolean.TRUE.equals(garage.getActive()) || !Objects.equals(q.getPublicTokenHash(), hash(token)) || q.getPublicTokenExpiresAt() == null || !q.getPublicTokenExpiresAt().isAfter(Instant.now()) || !List.of(QuoteStatus.PUBLISHED, QuoteStatus.ACCEPTED, QuoteStatus.DECLINED).contains(q.getStatus()))
      throw missing();
    if (accept != null) decision(q, accept, "PORTAL", null, null);
    var r = requestRepo.getOrThrow(garage.getId(), q.getRequestId());
    var v = r.getVehicleSnapshotJson();
    String display = String.join(" ", List.of(Objects.toString(v.get("make"), ""), Objects.toString(v.get("model"), ""), Objects.toString(v.get("year"), ""))).trim();
    return qm.toPublic(q, display, quoteItems(garage.getId(), q.getId()));
  }
}
