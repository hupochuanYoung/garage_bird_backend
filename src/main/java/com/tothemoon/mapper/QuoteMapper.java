package com.tothemoon.mapper;

import com.tothemoon.dto.portal.PublicQuoteDTO;
import com.tothemoon.dto.portal.PublicQuoteDTO.PublicQuoteItemDTO;
import com.tothemoon.dto.quote.QuoteDTO;
import com.tothemoon.dto.quote.QuoteDTO.QuoteItemDTO;
import com.tothemoon.dto.quote.QuoteInputDTO.QuoteItemInputDTO;
import com.tothemoon.entity.QuoteEntity;
import com.tothemoon.entity.QuoteItemEntity;
import com.tothemoon.util.PricingCalculator;
import com.tothemoon.util.TextUtils;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class QuoteMapper {
  public QuoteItemDTO toItemDto(QuoteItemEntity i) {
    return new QuoteItemDTO(i.getId(), i.getServiceId(), i.getUnitPriceCents(), PricingCalculator.grossCents(i.getUnitPriceCents(), i.getQuantityHundredths()), i.getDescription(), i.getQuantityHundredths(), i.getVatRateBp(), i.getUnit());
  }

  public PublicQuoteItemDTO toPublicItemDto(QuoteItemEntity i) {
    return new PublicQuoteItemDTO(i.getDescription(), i.getQuantityHundredths(), i.getUnit(), i.getUnitPriceCents(), PricingCalculator.grossCents(i.getUnitPriceCents(), i.getQuantityHundredths()));
  }

  public QuoteDTO toDto(QuoteEntity q, List<QuoteItemEntity> items, boolean detail, String shareUrl) {
    return new QuoteDTO(q.getId(), q.getRequestId(), q.getSubtotalCents(), q.getVatTotalCents(), q.getTotalCents(), q.getQuoteNumber(), q.getCurrency(), q.getCustomerNote(), q.getDecisionActor(), detail ? q.getDecisionNote() : null, q.getCancellationReason(), shareUrl, q.getVersion(), q.getStatus(), detail ? items.stream().map(this::toItemDto).toList() : null, q.getValidUntil(), q.getPublishedAt(), q.getAcceptedAt(), q.getDeclinedAt(), q.getDecisionChannel());
  }

  public PublicQuoteDTO toPublic(QuoteEntity q, String vehicleDisplay, List<QuoteItemEntity> items) {
    return new PublicQuoteDTO(q.getQuoteNumber(), vehicleDisplay, q.getCurrency(), q.getCustomerNote(), q.getVersion(), q.getStatus(), items.stream().map(this::toPublicItemDto).toList(), q.getSubtotalCents(), q.getVatTotalCents(), q.getTotalCents(), q.getValidUntil());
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
