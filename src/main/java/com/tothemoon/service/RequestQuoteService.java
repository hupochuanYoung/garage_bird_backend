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
    Map<String, Object> values = snake.convertValue(dto, new TypeReference<LinkedHashMap<String, Object>>() {
    });
    values.put("schema_version", 1);
    values.put("snapshot_at", Instant.now().toString());
    return values;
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
    List<RequestItemEntity> items = detail ? requestItems(r.getGarageId(), r.getId()) : List.of();
    var ids = items.stream().map(RequestItemEntity::getServiceId).filter(Objects::nonNull).distinct().toList();
    var rates = new HashMap<Long, Integer>();
    if (!ids.isEmpty()) {
      for (var entry : catalog.findByGarageIdAndIdIn(r.getGarageId(), ids)) {
        rates.put(entry.getId(), entry.getDefaultVatRateBp());
      }
    }
    return rm.toDto(r, items, rates, latest, accepted && !hasJob(r.getGarageId(), r.getId()), detail);
  }

  public RequestDTO getRequest(long g, long id) {
    return requestDto(requestRepo.getOrThrow(g, id), true);
  }

  public PageDTO<RequestDTO> requests(long g, String search, RequestType type, RequestStatus status, String display, Instant createdFrom, Instant createdBefore, int p, int size) {
    require(createdFrom == null || createdBefore == null || createdFrom.isBefore(createdBefore), "Invalid creation interval");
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
    var rows = requestRepo.filter(g, type, effective, bookingFilter, QuoteStatus.ACCEPTED, TextUtils.likePattern(search), createdFrom, createdBefore, page);
    if (rows.isEmpty()) return toPage(rows, r -> requestDto(r, false));
    var ids = rows.getContent().stream().map(RequestEntity::getId).toList();
    var latest = new HashMap<Long, QuoteEntity>();
    var accepted = new HashSet<Long>();
    for (var quote : qr.findByGarageIdAndRequestIdIn(g, ids)) {
      latest.put(quote.getRequestId(), quote);
      if (quote.getStatus() == QuoteStatus.ACCEPTED) accepted.add(quote.getRequestId());
    }
    accepted.removeAll(jobRepo.convertedRequestIds(g, ids));
    return toPage(rows, r -> rm.toDto(r, List.of(), Map.of(), latest.get(r.getId()), accepted.contains(r.getId()), false));
  }

  public RequestDTO submit(long g, RequestDTO in, RequestSource source, boolean publicView) {
    GarageEntity garage = garages.lockOrThrow(g);
    require(publicView || source != null && source != RequestSource.WEBSITE, "Invalid staff source");
    if (publicView && !Boolean.TRUE.equals(garage.getActive())) throw missing();
    require(in.customer() != null && (TextUtils.trimToNull(in.customer().phone()) != null || TextUtils.trimToNull(in.customer().email()) != null), "Contact required");
    require(in.vehicle() != null, "Vehicle information required");
    require(in.type() != RequestType.BOOKING || in.preferredDate() != null && in.preferredBucket() != null, "Preferred booking date and bucket required");
    require(in.items() != null && !in.items().isEmpty() || TextUtils.trimToNull(in.customerNote()) != null, "Describe the work");
    RequestEntity request = new RequestEntity();
    request.setGarageId(g);
    request.setRequestNumber("R-" + UUID.randomUUID());
    request.setType(in.type());
    request.setSource(publicView ? RequestSource.WEBSITE : source);
    request.setStatus(RequestStatus.PENDING);
    request.setCustomerSnapshotJson(snapshot(in.customer()));
    request.setVehicleSnapshotJson(snapshot(in.vehicle()));
    request.setContactChannel(in.contactChannel());
    request.setPreferredDate(in.preferredDate());
    request.setPreferredBucket(in.preferredBucket());
    request.setCustomerNote(in.customerNote());
    requestRepo.saveAndFlush(request);
    int order = 0;
    for (var item : in.items() == null ? List.<RequestDTO.RequestItemDTO>of() : in.items()) {
      String desc = TextUtils.trimToNull(item.description());
      GarageServiceEntity selected = null;
      if (item.serviceId() != null) {
        var svc = catalog.getOrThrow(g, item.serviceId());
        selected = svc;
        if (publicView && (!Boolean.TRUE.equals(svc.getActive()) || !Boolean.TRUE.equals(svc.getVisibleOnline()) || in.type() == RequestType.BOOKING && !Boolean.TRUE.equals(svc.getBookableOnline())))
          throw missing();
        if (desc == null) desc = svc.getName();
      }
      require(desc != null, "Item description required");
      var line = rm.fromItemInput(g, request.getId(), item, desc, order++);
      if (selected != null) line.capture(selected);
      requestItemRepo.saveAndFlush(line);
    }
    return requestDto(request, true);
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
    if (!detail) return qm.toDto(q, List.of(), null, url);
    var lines = quoteItems(q.getGarageId(), q.getId());
    return qm.toDto(q, lines, price(lines), url);
  }

  private PricingCalculator.Summary price(List<QuoteItemEntity> lines) {
    return PricingCalculator.calculate(lines.stream().map(i -> new PricingCalculator.Input(
      i.getUnitPriceCents(), i.getQuantityHundredths(), i.getVatRateBp(), false)).toList());
  }

  public PageDTO<QuoteDTO> quotes(long g, Long requestId, QuoteStatus status, Instant createdFrom, Instant createdBefore, int p, int size) {
    require(createdFrom == null || createdBefore == null || createdFrom.isBefore(createdBefore), "Invalid creation interval");
    Instant now = Instant.now();
    return toPage(qr.filter(g, requestId, status, QuoteStatus.PUBLISHED, QuoteStatus.EXPIRED, now, createdFrom, createdBefore, pageable(p, size)), q -> quoteDto(q, false, null));
  }

  public QuoteDTO quote(long g, long id) {
    return quoteDto(qr.getOrThrow(g, id), true, null);
  }

  private QuoteDTO.RevisionSummary summary(QuoteRepository.RevisionRow row) {
    Long previous = row.getPreviousTotalCents();
    return new QuoteDTO.RevisionSummary(row.getQuoteId(), row.getQuoteNumber(), row.getRevision(),
        row.getCurrency(), row.getSubtotalCents(), row.getVatTotalCents(), row.getTotalCents(), previous,
        previous == null ? null : row.getTotalCents() - previous, row.getPublishedAt());
  }

  public PageDTO<QuoteDTO.RevisionSummary> revisions(long garageId, long quoteId, int page, int size) {
    qr.getOrThrow(garageId, quoteId);
    return toPage(qr.revisions(garageId, quoteId, pageable(page, size)), this::summary);
  }

  public QuoteDTO.RevisionDetail revision(long garageId, long quoteId, int revision) {
    require(revision > 0, "Positive revision required");
    qr.getOrThrow(garageId, quoteId);
    var row = qr.revision(garageId, quoteId, revision).orElseThrow(Preconditions::missing);
    var published = QuoteMapper.restore(row.getPayload());
    return new QuoteDTO.RevisionDetail(summary(row), published.garage(), published.customer(),
        published.vehicle(), published.items(), published.pricing(), published.customerNote(), published.validUntil());
  }

  private List<QuoteItemEntity> setItems(QuoteEntity quote, QuoteDTO input) {
    require(input.items() != null && !input.items().isEmpty(), "Quote items required");
    var remaining = new HashMap<Long, QuoteItemEntity>();
    quoteItems(quote.getGarageId(), quote.getId()).forEach(line -> remaining.put(line.getId(), line));
    var seen = new HashSet<Long>();
    var lines = new ArrayList<QuoteItemEntity>();
    for (var item : input.items()) {
      require(TextUtils.trimToNull(item.description()) != null, "Description required");
      if (item.id() == null) {
        var line = qm.fromItemInput(quote.getGarageId(), quote.getId(), item, lines.size());
        if (item.serviceId() != null) line.capture(catalog.getOrThrow(quote.getGarageId(), item.serviceId()));
        lines.add(quoteItemRepo.saveAndFlush(line));
      } else {
        require(seen.add(item.id()), "Duplicate quote item id");
        var line = remaining.remove(item.id());
        if (line == null) throw missing();
        require(Objects.equals(line.getServiceId(), item.serviceId()) && line.getUnit() == item.unit(),
            "Use a new line to change service or unit");
        qm.applyItem(line, item, lines.size());
        lines.add(line);
      }
    }
    Instant removedAt = Instant.now();
    remaining.values().forEach(line -> line.setDeletedAt(removedAt));
    return lines;
  }

  public QuoteDTO createQuote(long g, long requestId, QuoteDTO in, boolean publish) {
    var garage = garages.lockOrThrow(g);
    var r = requestRepo.findForUpdate(g, requestId).orElseThrow(Preconditions::missing);
    conflict(r.isOpen(), "Request not open");
    conflict(qr.findByGarageIdAndRequestId(g, requestId).isEmpty(), "Request already has a quote; edit it instead");
    var quote = new QuoteEntity();
    quote.setGarageId(g);
    quote.setRequestId(requestId);
    quote.setQuoteNumber("Q-" + UUID.randomUUID());
    quote.setCurrency(garage.getCurrency());
    require(in.items() != null && in.items().stream().allMatch(item -> item.id() == null),
        "New quote items cannot carry ids");
    Instant created = Instant.now();
    quote.setGarageSnapshotJson(Snapshots.garage(garage, created));
    quote.setCustomerSnapshotJson(Snapshots.at(r.getCustomerSnapshotJson(), created));
    quote.setVehicleSnapshotJson(Snapshots.at(r.getVehicleSnapshotJson(), created));
    qr.saveAndFlush(quote);
    return saveQuote(r, quote, in, publish);
  }

  public QuoteDTO updateQuote(long g, long id, QuoteDTO in, boolean publish) {
    garages.lockOrThrow(g);
    long requestId = qr.getOrThrow(g, id).getRequestId();
    var r = requestRepo.findForUpdate(g, requestId).orElseThrow(Preconditions::missing);
    var q = qr.findForUpdate(g, id).orElseThrow(Preconditions::missing);
    conflict(r.isOpen() && !hasJob(g, r.getId()), "Request closed or converted");
    conflict(q.getStatus() != QuoteStatus.ACCEPTED, "Cancel the accepted quote before editing");
    q.resetDraft();
    return saveQuote(r, q, in, publish);
  }

  private QuoteDTO saveQuote(RequestEntity r, QuoteEntity q, QuoteDTO in, boolean publish) {
    var lines = setItems(q, in);
    var pricing = price(lines);
    require(!pricing.priceIncomplete(), "Quote items require a price and VAT rate");
    q.setSubtotalCents(pricing.subtotalCents());
    q.setVatTotalCents(pricing.vatTotalCents());
    q.setTotalCents(pricing.totalCents());
    q.setCustomerNote(in.customerNote());
    q.setValidUntil(in.validUntil());
    if (!publish) r.setStatus(RequestStatus.PENDING);
    return qm.toDto(q, lines, pricing, publish ? publishQuote(r, q, lines, pricing) : null);
  }

  private String publishQuote(RequestEntity request, QuoteEntity quote, List<QuoteItemEntity> items,
                              PricingCalculator.Summary pricing) {
    conflict(request.isOpen() && quote.getStatus() == QuoteStatus.DRAFT, "Only an open request's draft can be published");
    conflict(quote.getGarageSnapshotJson() != null && quote.getCustomerSnapshotJson() != null
        && quote.getVehicleSnapshotJson() != null, "Incomplete quote snapshots");
    Instant publishedAt = Instant.now();
    require(quote.getValidUntil() != null && quote.getValidUntil().isAfter(publishedAt)
        && !items.isEmpty() && !pricing.priceIncomplete(), "Valid expiry and priced items required");
    conflict(Objects.equals(quote.getTotalCents(), pricing.totalCents())
        && Objects.equals(quote.getSubtotalCents(), pricing.subtotalCents())
        && Objects.equals(quote.getVatTotalCents(), pricing.vatTotalCents()), "Quote totals do not match items");
    quote.setStatus(QuoteStatus.PUBLISHED);
    quote.setPublishedAt(publishedAt);
    if (quote.getFirstPublishedAt() == null) quote.setFirstPublishedAt(publishedAt);
    quote.setRevision(Math.incrementExact(quote.getRevision()));
    var snapshot = qm.freeze(qm.toDto(quote, items, pricing, null));
    conflict(qr.appendRevision(quote.getGarageId(), quote.getId(), snapshot) == 1, "Cannot record quote revision");
    request.setStatus(RequestStatus.AWAITING_CUSTOMER);
    return portalOrigin == null ? null : link(quote);
  }

  private String link(QuoteEntity q) {
    conflict(portalOrigin != null, "Sharing unavailable. Configure GARAGEBIRD_PORTAL_ORIGIN with an HTTPS origin.");
    byte[] tokenBytes = new byte[32];
    new SecureRandom().nextBytes(tokenBytes);
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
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
    long requestId = qr.getOrThrow(g, id).getRequestId();
    var r = requestRepo.findForUpdate(g, requestId).orElseThrow(Preconditions::missing);
    var q = qr.findForUpdate(g, id).orElseThrow(Preconditions::missing);
    String url = null;
    switch (in.action()) {
      case PUBLISH -> {
        if (q.effectiveStatus() == QuoteStatus.PUBLISHED) return quoteDto(q, true, null);
        var items = quoteItems(g, id);
        url = publishQuote(r, q, items, price(items));
      }
      case REISSUE_LINK -> {
        conflict(q.getStatus() == QuoteStatus.PUBLISHED && q.getValidUntil().isAfter(Instant.now()) && r.isOpen(), "Quote cannot be reissued");
        url = link(q);
      }
      case ACCEPT, DECLINE -> {
        require(in.contactChannel() != null && TextUtils.trimToNull(in.note()) != null, "Decision channel and evidence required");
        conflict(qr.revision(g, id, q.getRevision()).isPresent(), "Missing published revision");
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
    var version = qr.revision(garageId, q.getId(), q.getRevision()).orElseThrow(Preconditions::missing);
    var published = QuoteMapper.restore(version.getPayload());
    if (accept != null) decision(q, accept, "PORTAL", null, null);
    return qm.toPublic(q, published);
  }

  public void deleteRequests(long g, List<Long> ids) {
    validateDeletionIds(ids);
    garages.lockOrThrow(g);
    var rows = requestRepo.lockForDeletion(g, ids);
    validateDeletionTargets(ids, rows);
    var reasons = new HashMap<Long, String>();
    requestRepo.idsWithJobs(g, ids).forEach(id -> reasons.put(id, "HAS_JOBS"));
    for (var request : rows) {
      boolean junk = request.getStatus() == RequestStatus.CLOSED
          && (request.getClosedReason() == RequestClosedReason.SPAM
              || request.getClosedReason() == RequestClosedReason.DUPLICATE);
      if (request.getStatus() != RequestStatus.PENDING && !junk) {
        reasons.putIfAbsent(request.getId(), "INVALID_STATE");
      }
    }
    // A linked draft must qualify independently, but only the request is marked.
    var linked = qr.findByGarageIdAndRequestIdIn(g, ids);
    var blocked = quoteDeletionConflicts(g, linked);
    for (var quote : linked) {
      String reason = blocked.get(quote.getId());
      if (reason != null) reasons.putIfAbsent(quote.getRequestId(), reason);
    }
    validateDeletionConflicts(reasons);
    Instant now = Instant.now();
    rows.forEach(row -> row.setDeletedAt(now));
  }

  public void deleteQuotes(long g, List<Long> ids) {
    validateDeletionIds(ids);
    garages.lockOrThrow(g);
    var rows = qr.lockForDeletion(g, ids);
    validateDeletionTargets(ids, rows);
    validateDeletionConflicts(quoteDeletionConflicts(g, rows));
    Instant now = Instant.now();
    rows.forEach(row -> row.setDeletedAt(now));
  }

  private Map<Long, String> quoteDeletionConflicts(long g, List<QuoteEntity> quotes) {
    if (quotes.isEmpty()) return Map.of();
    var reasons = new HashMap<Long, String>();
    for (var quote : quotes) {
      if (quote.getRevision() > 0 || quote.getFirstPublishedAt() != null || quote.getPublishedAt() != null) {
        reasons.put(quote.getId(), "QUOTE_PUBLISHED");
      } else if (quote.getStatus() != QuoteStatus.DRAFT) {
        reasons.put(quote.getId(), "INVALID_STATE");
      }
    }
    var ids = quotes.stream().map(QuoteEntity::getId).toList();
    qr.idsWithRevisions(g, ids).forEach(id -> reasons.put(id, "QUOTE_PUBLISHED"));
    qr.idsWithJobs(g, ids).forEach(id -> reasons.putIfAbsent(id, "HAS_JOBS"));
    qr.idsWithJobItems(g, ids).forEach(id -> reasons.putIfAbsent(id, "RESOURCE_IN_USE"));
    return reasons;
  }
}
