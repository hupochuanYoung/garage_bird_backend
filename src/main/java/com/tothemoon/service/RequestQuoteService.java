package com.tothemoon.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.dto.portal.PublicQuoteDTO;
import com.tothemoon.dto.portal.PublicRequestReceiptDTO;
import com.tothemoon.dto.quote.QuoteActionDTO;
import com.tothemoon.dto.quote.QuoteDTO;
import com.tothemoon.dto.quote.QuoteInputDTO;
import com.tothemoon.dto.request.RequestDTO;
import com.tothemoon.dto.request.RequestInputDTO;
import com.tothemoon.dto.request.RequestUpdateDTO;
import com.tothemoon.entity.*;
import com.tothemoon.enums.*;
import com.tothemoon.mapper.QuoteMapper;
import com.tothemoon.mapper.RequestMapper;
import com.tothemoon.repository.QuoteRepository;
import com.tothemoon.util.PricingCalculator;
import com.tothemoon.util.TextUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

import static com.tothemoon.service.TenantData.*;

@Service
@Transactional
public class RequestQuoteService {
  private final TenantData d;
  private final RequestMapper rm;
  private final QuoteMapper qm;
  private final QuoteRepository qr;
  private final ObjectMapper snake;
  private final String portalOrigin;

  public RequestQuoteService(TenantData d, RequestMapper rm, QuoteMapper qm, QuoteRepository qr, ObjectMapper om, @Value("${garagebird.portal-origin:}") String origin) {
    this.d = d;
    this.rm = rm;
    this.qm = qm;
    this.qr = qr;
    this.snake = om.copy().setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
    this.portalOrigin = origin;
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
    return d.list(RequestItemEntity.class, g, " and e.requestId=:id", Map.of("id", id), " order by e.sortOrder,e.id");
  }

  private List<QuoteItemEntity> quoteItems(long g, long id) {
    return d.list(QuoteItemEntity.class, g, " and e.quoteId=:id", Map.of("id", id), " order by e.sortOrder,e.id");
  }

  private List<QuoteEntity> quotes(long g, long id) {
    return d.list(QuoteEntity.class, g, " and e.requestId=:id", Map.of("id", id), " order by e.version desc");
  }

  private QuoteEntity latest(long g, long id) {
    return quotes(g, id).stream().findFirst().orElse(null);
  }

  private boolean hasJob(long g, long id) {
    return !d.list(JobEntity.class, g, " and e.requestId=:id", Map.of("id", id), "").isEmpty();
  }

  private boolean open(RequestEntity r) {
    return !List.of(RequestStatus.CLOSED, RequestStatus.SPAM, RequestStatus.CONVERTED).contains(r.getStatus());
  }

  private QuoteEntity expire(QuoteEntity q) {
    if (q != null && q.getStatus() == QuoteStatus.PUBLISHED && q.getValidUntil() != null && !q.getValidUntil().isAfter(Instant.now()))
      q.setStatus(QuoteStatus.EXPIRED);
    return q;
  }

  private RequestDTO requestDto(RequestEntity r, boolean detail) {
    var latest = expire(latest(r.getGarageId(), r.getId()));
    return rm.toDto(r, detail ? requestItems(r.getGarageId(), r.getId()) : List.of(), latest, hasJob(r.getGarageId(), r.getId()), detail);
  }

  public RequestDTO getRequest(long g, long id) {
    return requestDto(d.find(RequestEntity.class, g, id), true);
  }

  public PageDTO<RequestDTO> requests(long g, String search, RequestType type, RequestStatus status, String display, int p, int size) {
    String w = "";
    Map<String, Object> a = new HashMap<>();
    if (type != null) {
      w += " and e.type=:type";
      a.put("type", type);
    }
    if (status != null) {
      w += " and e.status=:status";
      a.put("status", status);
    }
    if ("AWAITING_BOOKING".equals(display)) {
      w += " and e.status=:awaiting and exists (select q.id from QuoteEntity q where q.garageId=e.garageId and q.requestId=e.id and q.status=:accepted) and not exists (select j.id from JobEntity j where j.garageId=e.garageId and j.requestId=e.id)";
      a.put("awaiting", RequestStatus.AWAITING_CUSTOMER);
      a.put("accepted", QuoteStatus.ACCEPTED);
    } else if (display != null) {
      try {
        w += " and e.status=:display";
        a.put("display", RequestStatus.valueOf(display));
      } catch (IllegalArgumentException ex) {
        require(false, "Unknown display status");
      }
    }
    if (search != null && !search.isBlank()) {
      w += " and (lower(e.requestNumber) like :q or lower(cast(e.customerSnapshotJson as String)) like :q or lower(cast(e.vehicleSnapshotJson as String)) like :q)";
      a.put("q", "%" + search.toLowerCase(Locale.ROOT) + "%");
    }
    return d.page(RequestEntity.class, g, w, a, " order by e.createdAt desc,e.id desc", p, size, r -> requestDto(r, false));
  }

  public RequestDTO submit(long g, RequestInputDTO in, RequestSource source, boolean publicView) {
    GarageEntity garage = d.garage(g, true);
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
    d.insert(r);
    int order = 0;
    for (var item : in.items() == null ? List.<RequestInputDTO.RequestItemDTO>of() : in.items()) {
      String desc = TextUtils.trimToNull(item.description());
      if (item.serviceId() != null) {
        var svc = d.find(GarageServiceEntity.class, g, item.serviceId());
        if (publicView && (!Boolean.TRUE.equals(svc.getActive()) || !Boolean.TRUE.equals(svc.getVisibleOnline()) || in.type() == RequestType.BOOKING && !Boolean.TRUE.equals(svc.getBookableOnline())))
          throw missing();
        if (desc == null) desc = svc.getName();
      }
      require(desc != null, "Item description required");
      d.insert(rm.fromItemInput(g, r.getId(), item, desc, order++));
    }
    return requestDto(r, true);
  }

  public PublicRequestReceiptDTO submitPublic(long g, RequestInputDTO in) {
    submit(g, in, RequestSource.WEBSITE, true);
    return new PublicRequestReceiptDTO(true, Instant.now());
  }

  public RequestDTO updateRequest(long g, long id, RequestUpdateDTO in, Set<String> fields) {
    d.garage(g, true);
    var r = d.find(RequestEntity.class, g, id);
    if (fields.contains("internalNote")) r.setInternalNote(in.internalNote());
    if (in.action() == null) return requestDto(r, true);
    switch (in.action()) {
      case REVIEW -> {
        conflict(r.getStatus() == RequestStatus.PENDING, "Not pending");
        r.setStatus(RequestStatus.IN_REVIEW);
        r.setReviewedAt(Instant.now());
      }
      case CLOSE, MARK_SPAM -> {
        conflict(open(r), "Request closed or converted");
        require(in.action() == RequestAction.MARK_SPAM || in.closedReason() != null, "Close reason required");
        var reason = in.action() == RequestAction.MARK_SPAM ? RequestClosedReason.SPAM : in.closedReason();
        for (var q : quotes(g, id)) {
          if (q.getStatus() == QuoteStatus.ACCEPTED) conflict(false, "Cancel accepted quote explicitly");
          if (q.getStatus() == QuoteStatus.PUBLISHED || q.getStatus() == QuoteStatus.DRAFT) {
            q.setStatus(QuoteStatus.CANCELLED);
            q.setPublicTokenHash(null);
            q.setCancellationReason(reason.name());
          }
        }
        r.setStatus(in.action() == RequestAction.MARK_SPAM ? RequestStatus.SPAM : RequestStatus.CLOSED);
        r.setClosedAt(Instant.now());
        r.setClosedReason(reason);
      }
    }
    return requestDto(r, true);
  }

  private QuoteDTO quoteDto(QuoteEntity q, boolean detail, String url) {
    expire(q);
    return qm.toDto(q, detail ? quoteItems(q.getGarageId(), q.getId()) : List.of(), detail, url);
  }

  public PageDTO<QuoteDTO> quotes(long g, Long requestId, QuoteStatus status, int p, int size) {
    String w = "";
    Map<String, Object> a = new HashMap<>();
    if (requestId != null) {
      w += " and e.requestId=:id";
      a.put("id", requestId);
    }
    if (status != null) {
      w += " and e.status=:status";
      a.put("status", status);
      if (status == QuoteStatus.PUBLISHED) {
        w += " and e.validUntil>:now";
        a.put("now", Instant.now());
      }
    }
    return d.page(QuoteEntity.class, g, w, a, " order by e.id desc", p, size, q -> quoteDto(q, false, null));
  }

  public QuoteDTO quote(long g, long id) {
    return quoteDto(d.find(QuoteEntity.class, g, id), true, null);
  }

  private void setItems(QuoteEntity q, QuoteInputDTO in) {
    require(in.items() != null && !in.items().isEmpty(), "Quote items required");
    quoteItems(q.getGarageId(), q.getId()).forEach(d::delete);
    long gross = 0, net = 0, vat = 0;
    int order = 0;
    for (var i : in.items()) {
      if (i.serviceId() != null) d.find(GarageServiceEntity.class, q.getGarageId(), i.serviceId());
      var x = qm.fromItemInput(q.getGarageId(), q.getId(), i, order++);
      require(x.getDescription() != null, "Description required");
      var a = PricingCalculator.line(i.unitPriceCents(), i.quantityHundredths(), i.vatRateBp());
      gross = Math.addExact(gross, a.grossCents());
      net = Math.addExact(net, a.netCents());
      vat = Math.addExact(vat, a.vatCents());
      d.insert(x);
    }
    q.setSubtotalCents(net);
    q.setVatTotalCents(vat);
    q.setTotalCents(gross);
    q.setCustomerNote(in.customerNote());
    q.setValidUntil(in.validUntil());
  }

  public QuoteDTO createQuote(long g, long requestId, QuoteInputDTO in) {
    var garage = d.garage(g, true);
    var r = d.find(RequestEntity.class, g, requestId);
    conflict(open(r), "Request not open");
    var last = latest(g, requestId);
    var q = new QuoteEntity();
    q.setGarageId(g);
    q.setRequestId(requestId);
    q.setQuoteNumber(last == null ? "Q-" + UUID.randomUUID() : last.getQuoteNumber());
    q.setVersion(last == null ? 1 : last.getVersion() + 1);
    q.setCurrency(garage.getCurrency());
    d.insert(q);
    setItems(q, in);
    return quoteDto(q, true, null);
  }

  public QuoteDTO updateQuote(long g, long id, QuoteInputDTO in) {
    d.garage(g, true);
    var q = d.find(QuoteEntity.class, g, id);
    conflict(q.getStatus() == QuoteStatus.DRAFT, "Only draft quotes can be edited");
    setItems(q, in);
    return quoteDto(q, true, null);
  }

  private String link(QuoteEntity q) {
    require(portalOrigin != null && portalOrigin.startsWith("https://"), "Configure trusted HTTPS portal origin");
    byte[] b = new byte[32];
    new SecureRandom().nextBytes(b);
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    q.setPublicTokenHash(hash(token));
    q.setPublicTokenExpiresAt(q.getValidUntil());
    return portalOrigin.replaceAll("/+$", "") + "/quotes/" + token;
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
    d.garage(g, true);
    var q = d.find(QuoteEntity.class, g, id);
    var r = d.find(RequestEntity.class, g, q.getRequestId());
    String url = null;
    switch (in.action()) {
      case PUBLISH -> {
        if (q.getStatus() == QuoteStatus.PUBLISHED) return quoteDto(q, true, null);
        conflict(open(r) && q.getStatus() == QuoteStatus.DRAFT && latest(g, r.getId()).getId().equals(q.getId()), "Not current draft");
        require(q.getValidUntil() != null && q.getValidUntil().isAfter(Instant.now()) && !quoteItems(g, id).isEmpty(), "Valid expiry and items required");
        for (var old : quotes(g, r.getId()))
          if (!old.getId().equals(id) && List.of(QuoteStatus.PUBLISHED, QuoteStatus.ACCEPTED, QuoteStatus.DRAFT).contains(old.getStatus())) {
            conflict(!hasJob(g, r.getId()), "Existing job");
            old.setStatus(QuoteStatus.SUPERSEDED);
            old.setPublicTokenHash(null);
          }
        q.setStatus(QuoteStatus.PUBLISHED);
        q.setPublishedAt(Instant.now());
        r.setStatus(RequestStatus.AWAITING_CUSTOMER);
        url = link(q);
      }
      case REISSUE_LINK -> {
        conflict(q.getStatus() == QuoteStatus.PUBLISHED && q.getValidUntil().isAfter(Instant.now()) && open(r), "Quote cannot be reissued");
        url = link(q);
      }
      case ACCEPT, DECLINE -> {
        require(in.contactChannel() != null && TextUtils.trimToNull(in.note()) != null, "Decision channel and evidence required");
        decision(q, in.action() == QuoteAction.ACCEPT, actor, in.contactChannel(), in.note());
      }
      case CANCEL -> {
        require(TextUtils.trimToNull(in.reason()) != null, "Cancel reason required");
        conflict(!hasJob(g, r.getId()) && (q.getStatus() == QuoteStatus.PUBLISHED || q.getStatus() == QuoteStatus.ACCEPTED || q.getStatus() == QuoteStatus.DRAFT), "Cannot cancel");
        q.setStatus(QuoteStatus.CANCELLED);
        q.setCancellationReason(in.reason());
        q.setPublicTokenHash(null);
      }
    }
    return quoteDto(q, true, url);
  }

  public PublicQuoteDTO publicQuote(String token, Boolean accept) {
    require(token != null && token.length() <= 128, "Invalid token");
    var q = qr.findByPublicTokenHash(hash(token)).orElseThrow(TenantData::missing);
    var garage = d.garage(q.getGarageId(), true);
    q = d.find(QuoteEntity.class, garage.getId(), q.getId());
    d.refresh(q);
    if (!Boolean.TRUE.equals(garage.getActive()) || !Objects.equals(q.getPublicTokenHash(), hash(token)) || q.getPublicTokenExpiresAt() == null || !q.getPublicTokenExpiresAt().isAfter(Instant.now()) || !List.of(QuoteStatus.PUBLISHED, QuoteStatus.ACCEPTED, QuoteStatus.DECLINED).contains(q.getStatus()))
      throw missing();
    if (accept != null) decision(q, accept, "PORTAL", null, null);
    var r = d.find(RequestEntity.class, garage.getId(), q.getRequestId());
    var v = r.getVehicleSnapshotJson();
    String display = String.join(" ", List.of(Objects.toString(v.get("make"), ""), Objects.toString(v.get("model"), ""), Objects.toString(v.get("year"), ""))).trim();
    return qm.toPublic(q, display, quoteItems(garage.getId(), q.getId()));
  }
}
