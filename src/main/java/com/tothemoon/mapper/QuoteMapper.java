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
import com.tothemoon.util.TextUtils;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class QuoteMapper {
  private QuoteItemDTO toItemDto(QuoteItemEntity i, LineAmounts amounts) {
    return new QuoteItemDTO(i.getId(), i.getServiceId(), i.getUnitPriceCents(), amounts.grossCents(),
      amounts.vatCents(), i.getDescription(), i.getQuantityHundredths(), i.getVatRateBp(), i.getUnit(), i.getDeletedAt() != null, i.getDeletedAt());
  }

  private PublicQuoteItemDTO toPublicItemDto(QuoteItemEntity i, LineAmounts amounts) {
    return new PublicQuoteItemDTO(i.getDescription(), i.getQuantityHundredths(), i.getUnit(),
      i.getUnitPriceCents(), amounts.grossCents(), i.getVatRateBp(), amounts.vatCents());
  }

  public QuoteDTO toDto(QuoteEntity q, List<QuoteItemEntity> items, Summary pricing, String shareUrl) {
    var lines = pricing == null ? null : IntStream.range(0, items.size())
      .mapToObj(index -> toItemDto(items.get(index), pricing.lines().get(index))).toList();
    return new QuoteDTO(q.getId(), q.getRequestId(), PricingMapper.quote(q, pricing), q.getQuoteNumber(),
      q.getCurrency(), q.getCustomerNote(), q.getDecisionActor(), pricing == null ? null : q.getDecisionNote(),
      q.getCancellationReason(), shareUrl, q.effectiveStatus(), lines, q.getValidUntil(), q.getCreatedAt(),
      q.getPublishedAt(), q.getFirstPublishedAt(), q.getAcceptedAt(), q.getDeclinedAt(), q.getDecisionChannel(), q.getDeletedAt() != null, q.getDeletedAt());
  }

  public PublicQuoteDTO toPublic(QuoteEntity q, String vehicleDisplay, List<QuoteItemEntity> items, Summary pricing) {
    var lines = IntStream.range(0, items.size())
      .mapToObj(index -> toPublicItemDto(items.get(index), pricing.lines().get(index))).toList();
    return new PublicQuoteDTO(q.getQuoteNumber(), vehicleDisplay, q.getCurrency(), q.getCustomerNote(),
      q.effectiveStatus(), lines, PricingMapper.quote(q, pricing), q.getValidUntil());
  }

  public QuoteItemEntity fromItemInput(Long garageId, Long quoteId, QuoteItemDTO in, int sortOrder) {
    QuoteItemEntity quoteItem = new QuoteItemEntity();
    quoteItem.setGarageId(garageId);
    quoteItem.setQuoteId(quoteId);
    quoteItem.setServiceId(in.serviceId());
    quoteItem.setDescription(TextUtils.trimToNull(in.description()));
    quoteItem.setQuantityHundredths(in.quantityHundredths());
    quoteItem.setUnit(in.unit());
    quoteItem.setUnitPriceCents(in.unitPriceCents());
    quoteItem.setVatRateBp(in.vatRateBp());
    quoteItem.setSortOrder(sortOrder);
    return quoteItem;
  }
}
