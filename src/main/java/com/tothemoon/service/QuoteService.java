package com.tothemoon.service;

import com.tothemoon.access.CurrentUser;
import com.tothemoon.access.AuditContext;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.portal.PublicQuoteDTO;
import com.tothemoon.dto.portal.PublicQuoteReceiptDTO;
import com.tothemoon.dto.quote.QuoteActionDTO;
import com.tothemoon.dto.quote.QuoteDTO;
import com.tothemoon.entity.*;
import com.tothemoon.enums.*;
import com.tothemoon.mapper.QuoteMapper;
import com.tothemoon.repository.*;
import com.tothemoon.util.PricingCalculator;
import com.tothemoon.util.Preconditions;
import com.tothemoon.util.TextUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

import static com.tothemoon.util.Preconditions.*;

@Service
@Transactional
public class QuoteService {
  private final GarageRepository garages;
  private final QuoteRepository qr;
  private final QuoteItemRepository quoteItemRepo;
  private final JobRepository jobRepo;
  private final GarageServiceRepository catalog;
  private final QuoteMapper qm;
  private final ObjectMapper snake;
  private final String portalOrigin;

  private final CurrentUser user;

  public QuoteService(GarageRepository garages, QuoteRepository qr, QuoteItemRepository quoteItemRepo,
      JobRepository jobRepo, GarageServiceRepository catalog, QuoteMapper qm, ObjectMapper om,
      CurrentUser user, @Value("${garagebird.portal-origin:}") String origin) {
    this.user = user;
    this.garages = garages;
    this.quoteItemRepo = quoteItemRepo;
    this.jobRepo = jobRepo;
    this.catalog = catalog;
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

  private List<QuoteItemEntity> quoteItems(long g, long id) {
    return quoteItemRepo.findByGarageIdAndQuoteIdOrderBySortOrderAscIdAsc(g, id);
  }

  private QuoteDTO quoteDto(QuoteEntity q, boolean detail, String url) {
    if (!detail) return qm.toDto(q, List.of(), null, url);
    var lines = quoteItems(q.getGarageId(), q.getId());
    return qm.toDto(q, lines, price(lines), url);
  }

  private PricingCalculator.Summary price(List<QuoteItemEntity> lines) {
    try {
      return PricingCalculator.calculate(lines.stream().map(line -> new PricingCalculator.Input(
          line.getUnitPriceCents(), line.getQuantityHundredths(), line.getVatRateBp(), false)).toList());
    } catch (ArithmeticException overflow) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quote amount out of range", overflow);
    }
  }

  public PageDTO<QuoteDTO> quotes(long g, QuoteType type, IntakeSource source, String search, List<QuoteStatus> statuses, Instant createdFrom, Instant createdBefore, int p, int size) {
    require(createdFrom == null || createdBefore == null || createdFrom.isBefore(createdBefore), "Invalid creation interval");
    Instant now = Instant.now();
    List<QuoteStatus> selected = statuses == null || statuses.isEmpty() ? List.of(QuoteStatus.values()) : statuses;
    return toPage(qr.filter(g, type, source, TextUtils.likePattern(search), selected, QuoteStatus.PUBLISHED,
        selected.contains(QuoteStatus.EXPIRED), now, createdFrom, createdBefore, pageable(p, size)),
        quote -> quoteDto(quote, false, null));
  }

  public QuoteDTO quote(long garageId, long quoteId, Integer revision) {
    require(revision == null || revision > 0, "Positive revision required");
    var quote = qr.getOrThrow(garageId, quoteId);
    if (revision == null) return quoteDto(quote, true, null);
    var snapshot = qr.revision(garageId, quoteId, revision).orElseThrow(Preconditions::missing);
    return qm.toHistorical(quote, QuoteMapper.restore(snapshot));
  }

  public PublicQuoteReceiptDTO submitPublic(long garageId, QuoteDTO input) {
    var quote = create(garageId, input, true, false);
    return new PublicQuoteReceiptDTO(true, quote.createdAt());
  }

  public QuoteDTO createQuote(long garageId, QuoteDTO input, boolean publish) {
    return create(garageId, input, false, publish);
  }

  private QuoteDTO create(long garageId, QuoteDTO input, boolean portal, boolean publish) {
    var garage = garages.lockOrThrow(garageId);
    if (portal && !Boolean.TRUE.equals(garage.getActive())) throw missing();
    require(input.type() != null, "Quote type required");
    require(input.customer() != null && input.vehicle() != null, "Customer and vehicle required");
    require(portal || input.source() != IntakeSource.WEBSITE, "Invalid staff source");
    require(input.items() != null && !input.items().isEmpty()
        && input.items().stream().allMatch(item -> item.id() == null), "New service lines required");
    var quote = new QuoteEntity();
    quote.setGarageId(garageId);
    quote.setType(input.type());
    quote.setSource(portal ? IntakeSource.WEBSITE : Objects.requireNonNullElse(input.source(), IntakeSource.APP));
    quote.setStatus(portal ? QuoteStatus.PENDING : QuoteStatus.DRAFT);
    quote.setCurrency(garage.getCurrency());
    long nextQuoteNumber = Math.incrementExact(garage.getLastQuoteSequence());
    garage.setLastQuoteSequence(nextQuoteNumber);
    quote.setQuoteNumber(String.format(Locale.ROOT, "%04d", nextQuoteNumber));
    quote.setCustomerNote(input.customerNote());
    quote.setGarageSnapshot(Snapshots.garage(garage, Instant.now()));
    quote.setCustomerSnapshot(snapshot(input.customer()));
    quote.setVehicleSnapshot(snapshot(input.vehicle()));
    preferences(quote, input);
    qr.saveAndFlush(quote);
    return saveQuote(quote, input, portal, publish);
  }

  private void preferences(QuoteEntity quote, QuoteDTO input) {
    require((input.preferredDate() == null) == (input.preferredBucket() == null)
        && (quote.getType() != QuoteType.BOOKING || input.preferredDate() != null),
        "Provide date and bucket together, required for booking");
    var customer = quote.getCustomerSnapshot();
    boolean phone = TextUtils.trimToNull((String) customer.get("phone")) != null;
    boolean email = TextUtils.trimToNull((String) customer.get("email")) != null;
    var channel = input.contactChannel();
    require(channel == null ? phone || email : channel == ContactChannel.EMAIL ? email : phone,
        "Provide contact details for the selected channel");
    quote.setPreferredDate(input.preferredDate());
    quote.setPreferredBucket(input.preferredBucket());
    quote.setContactChannel(channel);
  }

  private QuoteEntity lockedQuote(long garageId, long id) {
    garages.lockOrThrow(garageId);
    return qr.findForUpdate(garageId, id).orElseThrow(Preconditions::missing);
  }

  public QuoteDTO updateQuote(long garageId, long id, QuoteDTO input, boolean publish) {
    var quote = lockedQuote(garageId, id);
    conflict(quote.getStatus() != QuoteStatus.ACCEPTED && quote.getStatus() != QuoteStatus.CLOSED
        && jobRepo.findByGarageIdAndQuoteId(garageId, id).isEmpty(), "Quote is locked");
    require(input.type() == null || input.type() == quote.getType(), "Cannot change quote type");
    preferences(quote, input);
    quote.resetDraft();
    return saveQuote(quote, input, false, publish);
  }

  private QuoteItemEntity newLine(QuoteEntity quote, QuoteDTO.QuoteItemDTO input, boolean portal) {
    require(input.serviceId() != null, "Select a service");
    var service = catalog.getOrThrow(quote.getGarageId(), input.serviceId());
    if (!Boolean.TRUE.equals(service.getActive()) || portal && (!Boolean.TRUE.equals(service.getVisibleOnline())
        || quote.getType() == QuoteType.BOOKING && !Boolean.TRUE.equals(service.getBookableOnline()))) throw missing();
    Integer rate = service.getDefaultVatRateBp();
    require(rate != null, "Service VAT required");
    Long price = service.getPricingType() == PricingType.FREE ? Long.valueOf(0) : service.getDefaultPriceCents();
    if (!portal && input.unitPriceCents() != null) price = input.unitPriceCents();
    require(price != null && price >= 0, "Service price required");
    if (!portal) {
      require(input.unit() == null || input.unit() == service.getUnit(), "Unit comes from service");
      require(input.vatRateBp() == null || rate.equals(input.vatRateBp()), "VAT comes from service");
    }
    var line = new QuoteItemEntity();
    line.setGarageId(quote.getGarageId());
    line.setQuoteId(quote.getId());
    line.setServiceId(service.getId());
    line.capture(service);
    line.setUnit(service.getUnit());
    line.setVatRateBp(rate);
    line.setQuantityHundredths(Objects.requireNonNullElse(input.quantityHundredths(), 100));
    line.setUnitPriceCents(price);
    line.setDescription(service.getName());
    return line;
  }

  private void updateLine(QuoteItemEntity line, QuoteDTO.QuoteItemDTO input) {
    require(Objects.equals(input.serviceId(), line.getServiceId())
        && (input.unit() == null || input.unit() == line.getUnit())
        && (input.description() == null || input.description().equals(line.getDescription()))
        && (input.vatRateBp() == null || input.vatRateBp().equals(line.getVatRateBp())),
        "Only quantity and price of an existing line can change");
    if (input.quantityHundredths() != null) {
      require(input.quantityHundredths() > 0, "Quantity must be positive");
      line.setQuantityHundredths(input.quantityHundredths());
    }
    if (input.unitPriceCents() != null) line.setUnitPriceCents(input.unitPriceCents());
  }

  private QuoteDTO saveQuote(QuoteEntity quote, QuoteDTO input, boolean portal, boolean publish) {
    require(input.items() != null && !input.items().isEmpty(), "Quote items required");
    var remaining = new HashMap<Long, QuoteItemEntity>();
    quoteItems(quote.getGarageId(), quote.getId()).forEach(line -> remaining.put(line.getId(), line));
    var seen = new HashSet<Long>();
    var lines = new ArrayList<QuoteItemEntity>();
    for (var item : input.items()) {
      QuoteItemEntity line;
      if (item.id() == null) {
        line = newLine(quote, item, portal);
      } else {
        require(seen.add(item.id()), "Duplicate quote item id");
        line = remaining.remove(item.id());
        if (line == null) throw missing();
        updateLine(line, item);
      }
      line.setSortOrder(lines.size());
      lines.add(line);
    }
    var pricing = price(lines);
    require(!pricing.priceIncomplete(), "Quote items require a price and VAT rate");
    Instant removedAt = Instant.now();
    remaining.values().forEach(line -> line.setDeletedAt(removedAt));
    for (var line : lines) if (line.getId() == null) quoteItemRepo.save(line);
    quote.setSubtotalCents(pricing.subtotalCents());
    quote.setVatTotalCents(pricing.vatTotalCents());
    quote.setTotalCents(pricing.totalCents());
    if (input.quoteNote() != null) quote.setQuoteNote(TextUtils.trimToNull(input.quoteNote()));
    if (!portal) {
      quote.setInternalNote(input.internalNote());
      quote.setValidUntil(input.validUntil());
    }
    String url = publish ? publishQuote(quote, lines, pricing) : null;
    return qm.toDto(quote, lines, pricing, url);
  }

  private String publishQuote(QuoteEntity quote, List<QuoteItemEntity> items, PricingCalculator.Summary pricing) {
    conflict(quote.getStatus() == QuoteStatus.DRAFT || quote.getStatus() == QuoteStatus.PENDING,
        "Only a pending quote or draft can be published");
    conflict(quote.getGarageSnapshot() != null && quote.getCustomerSnapshot() != null
        && quote.getVehicleSnapshot() != null, "Incomplete quote snapshots");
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
    String url = portalOrigin == null ? null : link(quote);
    var snapshot = qm.freeze(qm.toDto(quote, items, pricing, null));
    conflict(qr.appendRevision(quote.getGarageId(), quote.getId(), snapshot, user.name(),
        snake.valueToTree(AuditContext.snapshot(user.name())).toString()) == 1, "Cannot record quote revision");
    return url;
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
    var q = qr.findForUpdate(g, id).orElseThrow(Preconditions::missing);
    String url = null;
    switch (in.action()) {
      case PUBLISH -> {
        if (q.effectiveStatus() == QuoteStatus.PUBLISHED) return quoteDto(q, true, null);
        var items = quoteItems(g, id);
        url = publishQuote(q, items, price(items));
      }
      case REISSUE_LINK -> {
        conflict(q.getStatus() == QuoteStatus.PUBLISHED && q.getValidUntil().isAfter(Instant.now()), "Quote cannot be reissued");
        url = link(q);
      }
      case ACCEPT, DECLINE -> {
        require(in.contactChannel() != null && TextUtils.trimToNull(in.note()) != null, "Decision channel and evidence required");
        conflict(qr.revision(g, id, q.getRevision()).isPresent(), "Missing published revision");
        decision(q, in.action() == QuoteAction.ACCEPT, actor, in.contactChannel(), in.note());
      }
      case CLOSE -> {
        conflict(q.getStatus() == QuoteStatus.PENDING || q.getStatus() == QuoteStatus.DRAFT,
            "Only open intake can be closed");
        require(in.reason() != null, "Closure reason required");
        q.setClosedReason(QuoteClosedReason.valueOf(in.reason()));
        q.setClosedAt(Instant.now());
        q.setStatus(QuoteStatus.CLOSED);
      }
      case CANCEL -> {
        require(TextUtils.trimToNull(in.reason()) != null && in.reason().length() <= 255, "Cancel reason required");
        conflict(jobRepo.findByGarageIdAndQuoteId(g, id).isEmpty() && (q.getStatus() == QuoteStatus.PUBLISHED || q.getStatus() == QuoteStatus.ACCEPTED || q.getStatus() == QuoteStatus.DRAFT), "Cannot cancel");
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
    var published = QuoteMapper.restore(version);
    if (accept != null) decision(q, accept, "PORTAL", null, null);
    return qm.toPublic(q, published);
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
      } else if (quote.getStatus() != QuoteStatus.DRAFT && quote.getStatus() != QuoteStatus.PENDING) {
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
