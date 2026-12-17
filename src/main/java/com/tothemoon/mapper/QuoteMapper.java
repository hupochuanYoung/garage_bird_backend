package com.tothemoon.mapper;

import com.tothemoon.dto.*;
import com.tothemoon.entity.QuoteEntity;
import com.tothemoon.entity.QuoteItemEntity;
import com.tothemoon.util.PricingCalculator;
import com.tothemoon.util.TextUtils;
import java.util.List;
import org.springframework.stereotype.Component;

/** Never exposes public_token_hash. Totals are computed by the service, never taken from DTO input. */
@Component
public class QuoteMapper {

  public QuoteItemDTO toItemDto(QuoteItemEntity i) {
    return new QuoteItemDTO(
        i.getId(),
        i.getServiceId(),
        i.getDescription(),
        i.getQuantityHundredths(),
        i.getUnit(),
        i.getUnitPriceCents(),
        i.getVatRateBp(),
        PricingCalculator.grossCents(i.getUnitPriceCents(), i.getQuantityHundredths()));
  }

  public PublicQuoteItemDTO toPublicItemDto(QuoteItemEntity i) {
    return new PublicQuoteItemDTO(
        i.getDescription(),
        i.getQuantityHundredths(),
        i.getUnit(),
        i.getUnitPriceCents(),
        PricingCalculator.grossCents(i.getUnitPriceCents(), i.getQuantityHundredths()));
  }

  public QuoteSummaryDTO toSummary(QuoteEntity q) {
    return new QuoteSummaryDTO(
        q.getId(),
        q.getRequestId(),
        q.getQuoteNumber(),
        q.getVersion(),
        q.getStatus(),
        q.getCurrency(),
        q.getTotalCents(),
        q.getValidUntil());
  }

  public QuoteDetailDTO toDetail(QuoteEntity q, List<QuoteItemEntity> items) {
    return new QuoteDetailDTO(
        toSummary(q),
        items.stream().map(this::toItemDto).toList(),
        q.getSubtotalCents(),
        q.getVatTotalCents(),
        q.getCustomerNote(),
        q.getSentAt(),
        q.getAcceptedAt(),
        q.getDeclinedAt());
  }

  public PublicQuoteDTO toPublic(QuoteEntity q, String vehicleDisplay, List<QuoteItemEntity> items) {
    return new PublicQuoteDTO(
        q.getQuoteNumber(),
        q.getVersion(),
        q.getStatus(),
        vehicleDisplay,
        items.stream().map(this::toPublicItemDto).toList(),
        q.getSubtotalCents(),
        q.getVatTotalCents(),
        q.getTotalCents(),
        q.getCurrency(),
        q.getCustomerNote(),
        q.getValidUntil());
  }

  public QuoteItemEntity fromItemInput(Long garageId, Long quoteId, QuoteItemInputDTO in, int sortOrder) {
    QuoteItemEntity i = new QuoteItemEntity();
    i.setGarageId(garageId);
    i.setQuoteId(quoteId);
    i.setServiceId(in.serviceId());
    i.setDescription(TextUtils.trimToNull(in.description()));
    i.setQuantityHundredths(in.quantityHundredths());
    i.setUnit(in.unit());
    i.setUnitPriceCents(in.unitPriceCents());
    i.setVatRateBp(in.vatRateBp());
    i.setSortOrder(sortOrder);
    return i;
  }
}
