package com.tothemoon.mapper;

import com.tothemoon.dto.portal.PublicQuoteDTO;
import com.tothemoon.dto.portal.PublicQuoteDTO.PublicQuoteItemDTO;
import com.tothemoon.dto.quote.QuoteDTO;
import com.tothemoon.dto.quote.QuoteDTO.QuoteItemDTO;
import com.tothemoon.entity.QuoteEntity;
import com.tothemoon.entity.QuoteItemEntity;
import com.tothemoon.util.PricingCalculator.LineAmounts;
import com.tothemoon.util.PricingCalculator.Summary;
import java.util.stream.IntStream;
import com.tothemoon.enums.*;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.tothemoon.dto.common.*;
import com.tothemoon.dto.quote.QuoteDTO.GarageSnapshot;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
public class QuoteMapper {
  private QuoteItemDTO toItemDto(QuoteItemEntity i, LineAmounts amounts) {
    return new QuoteItemDTO(i.getId(), i.getServiceId(), i.getUnitPriceCents(), amounts.grossCents(),
      amounts.vatCents(), i.getDescription(), i.getQuantityHundredths(), i.getVatRateBp(), i.getUnit(), i.getDeletedAt() != null, i.getDeletedAt(),
      SnapshotMapper.toServiceDto(i.getServiceSnapshot()));
  }

  private final SnapshotMapper snapshots = new SnapshotMapper();

  private GarageSnapshot garage(Map<String, Object> values) {
    return new GarageSnapshot((String) values.get("name"), (String) values.get("phone"),
        (String) values.get("email"), (String) values.get("address_line1"),
        (String) values.get("address_line2"), (String) values.get("city"),
        (String) values.get("county"), (String) values.get("eircode"));
  }

  public QuoteDTO toDto(QuoteEntity q, List<QuoteItemEntity> items, Summary pricing, String shareUrl) {
    var vehicle = snapshots.toVehicleDto(q.getVehicleSnapshot());
    if (pricing == null) {
      vehicle = new VehicleIdentityDTO(vehicle.regNumber(), vehicle.regCountry(), vehicle.make(), vehicle.model(),
          null, null, null, null, null, null);
    }
    var lines = pricing == null ? null : IntStream.range(0, items.size())
      .mapToObj(index -> toItemDto(items.get(index), pricing.lines().get(index))).toList();
    return new QuoteDTO(q.getId(), q.getType(), q.getSource(), q.getContactChannel(), q.getPreferredDate(),
      q.getPreferredBucket(), pricing == null ? null : q.getInternalNote(), q.getQuoteNote(), q.getClosedAt(),
      q.getClosedReason(), PricingMapper.quote(q, pricing), q.getQuoteNumber(),
      q.getCurrency(), q.getCustomerNote(), q.getDecisionActor(), pricing == null ? null : q.getDecisionNote(),
      q.getCancellationReason(), shareUrl, q.effectiveStatus(), lines, q.getValidUntil(), q.getCreatedAt(),
      q.getPublishedAt(), q.getFirstPublishedAt(), q.getAcceptedAt(), q.getDeclinedAt(), q.getDecisionChannel(), q.getDeletedAt() != null, q.getDeletedAt(),
      q.getRevision(), pricing == null ? null : garage(q.getGarageSnapshot()),
      snapshots.toCustomerDto(q.getCustomerSnapshot()), vehicle);
  }

  // Private storage format. HTTP read-only fields must also be readable from trusted JSONB.
  private static final ObjectMapper STORAGE = JsonMapper.builder().findAndAddModules()
      .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
      .disable(MapperFeature.USE_ANNOTATIONS)
      .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
      .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

  public record PublishedQuote(int schemaVersion, Instant snapshotAt, String quoteNumber,
      int revision, GarageSnapshot garage, ContactDTO customer, VehicleIdentityDTO vehicle,
      String currency, PricingDTO pricing, List<QuoteItemDTO> items, String customerNote, Instant validUntil,
      QuoteType type, IntakeSource source, ContactChannel contactChannel, java.time.LocalDate preferredDate,
      BookingBucket preferredBucket, String quoteNote) {}

  public String freeze(QuoteDTO quote) {
    var published = new PublishedQuote(1, quote.publishedAt(), quote.quoteNumber(), quote.revision(),
        quote.garage(), quote.customer(), quote.vehicle(), quote.currency(), quote.pricing(),
        quote.items(), quote.customerNote(), quote.validUntil(),
        quote.type(), quote.source(), quote.contactChannel(), quote.preferredDate(), quote.preferredBucket(), quote.quoteNote());
    try {
      return STORAGE.writeValueAsString(published);
    } catch (JsonProcessingException failure) {
      throw new IllegalStateException("Cannot serialize quote revision", failure);
    }
  }

  /** Preserve the original timestamp and version when copying published work into a job. */
  public static Map<String, Object> serviceSnapshot(QuoteItemDTO item) {
    if (item.serviceSnapshot() == null) return null;
    return STORAGE.convertValue(item.serviceSnapshot(),
        new TypeReference<Map<String, Object>>() {});
  }

  public static PublishedQuote restore(String json) {
    try {
      var published = STORAGE.readValue(json, PublishedQuote.class);
      if (published.schemaVersion() != 1) throw new IllegalStateException("Unsupported quote format");
      return published;
    } catch (JsonProcessingException failure) {
      throw new IllegalStateException("Cannot restore quote revision", failure);
    }
  }

  // Only immutable identity and creation metadata come from the parent quote.
  public QuoteDTO toHistorical(QuoteEntity quote, PublishedQuote published) {
    return new QuoteDTO(quote.getId(), published.type(), published.source(), published.contactChannel(),
        published.preferredDate(), published.preferredBucket(), null, published.quoteNote(), null, null, published.pricing(), published.quoteNumber(),
        published.currency(), published.customerNote(), null, null, null, null, QuoteStatus.PUBLISHED,
        published.items(), published.validUntil(), quote.getCreatedAt(), published.snapshotAt(),
        quote.getFirstPublishedAt(), null, null, null, false, null, published.revision(),
        published.garage(), published.customer(), published.vehicle());
  }

  public PublicQuoteDTO toPublic(QuoteEntity quote, PublishedQuote published) {
    var vehicle = published.vehicle();
    String display = java.util.stream.Stream.of(vehicle.make(), vehicle.model(), vehicle.year())
        .filter(java.util.Objects::nonNull).map(Object::toString).collect(java.util.stream.Collectors.joining(" "));
    var items = published.items().stream().map(item -> new PublicQuoteItemDTO(item.description(),
        item.quantityHundredths(), item.unit(), item.unitPriceCents(), item.lineTotalCents(),
        item.vatRateBp(), item.lineVatCents())).toList();
    return new PublicQuoteDTO(published.quoteNumber(), display, published.currency(), published.customerNote(),
        published.quoteNote(), quote.effectiveStatus(), items, published.pricing(), published.validUntil(), published.revision(), published.garage());
  }
}
