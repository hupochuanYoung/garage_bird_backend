package com.tothemoon.mapper;

import com.tothemoon.dto.request.RequestDTO;
import com.tothemoon.dto.request.RequestDTO.RequestItemDTO;
import com.tothemoon.entity.QuoteEntity;
import com.tothemoon.entity.RequestEntity;
import com.tothemoon.entity.RequestItemEntity;
import com.tothemoon.enums.RequestStatus;
import com.tothemoon.util.TextUtils;
import com.tothemoon.enums.ServiceCategory;
import com.tothemoon.enums.PricingType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class RequestMapper {
  private final SnapshotMapper snapshots;

  public RequestMapper(SnapshotMapper snapshots) {
    this.snapshots = snapshots;
  }

  public RequestItemDTO toItemDto(RequestItemEntity i, Integer rate) {
    return new RequestItemDTO(i.getServiceId(), i.getDescription(), i.getNote(), i.getQuantityHundredths(), rate, i.getDeletedAt() != null, i.getDeletedAt(),
      i.getServiceName(), i.getServiceCategory() == null ? null : ServiceCategory.valueOf(i.getServiceCategory()),
      i.getPricingType() == null ? null : PricingType.valueOf(i.getPricingType()), i.getEstimatedMinutes(), i.getUnit());
  }

  public RequestItemEntity fromItemInput(
    Long garageId, Long requestId, RequestItemDTO in, String resolvedDescription, int sortOrder) {
    RequestItemEntity requestItem = new RequestItemEntity();
    requestItem.setGarageId(garageId);
    requestItem.setRequestId(requestId);
    requestItem.setServiceId(in.serviceId());
    // description is a snapshot: the service layer resolves it from the catalog for catalog items
    requestItem.setDescription(resolvedDescription);
    requestItem.setQuantityHundredths(in.quantityHundredths() == null ? 100 : in.quantityHundredths());
    requestItem.setNote(TextUtils.trimToNull(in.note()));
    requestItem.setSortOrder(sortOrder);
    return requestItem;
  }

  public RequestDTO toDto(RequestEntity r, List<RequestItemEntity> items, Map<Long, Integer> rates, QuoteEntity latest, boolean acceptedWithoutJob, boolean detail) {
    String displayStatus = r.getStatus() == RequestStatus.AWAITING_CUSTOMER && acceptedWithoutJob ? "AWAITING_BOOKING" : r.getStatus().name();
    return new RequestDTO(r.getId(), r.getCustomerId(), r.getVehicleId(), latest == null ? null : latest.getId(), latest == null ? null : latest.getTotalCents(), r.getRequestNumber(), displayStatus, r.getCustomerNote(), detail ? r.getInternalNote() : null, r.getType(), r.getStatus(), r.getSource(), r.getContactChannel(), snapshots.toCustomerDto(r.getCustomerSnapshotJson()), snapshots.toVehicleDto(r.getVehicleSnapshotJson()), detail ? items.stream().map(i -> toItemDto(i, i.getServiceId() == null ? null : rates.get(i.getServiceId()))).toList() : null, r.getPreferredDate(), r.getPreferredBucket(), latest == null ? null : latest.effectiveStatus(), latest == null ? null : latest.getValidUntil(), r.getCreatedAt(), r.getClosedReason(), r.getDeletedAt() != null, r.getDeletedAt());
  }
}
