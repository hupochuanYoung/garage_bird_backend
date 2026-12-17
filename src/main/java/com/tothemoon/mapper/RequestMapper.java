package com.tothemoon.mapper;

import com.tothemoon.dto.request.RequestDTO;
import com.tothemoon.dto.request.RequestInputDTO.RequestItemDTO;
import com.tothemoon.entity.QuoteEntity;
import com.tothemoon.entity.RequestEntity;
import com.tothemoon.entity.RequestItemEntity;
import com.tothemoon.enums.QuoteStatus;
import com.tothemoon.enums.RequestStatus;
import com.tothemoon.util.TextUtils;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RequestMapper {
  private final SnapshotMapper snapshots;

  public RequestMapper(SnapshotMapper snapshots) {
    this.snapshots = snapshots;
  }

  public RequestItemDTO toItemDto(RequestItemEntity i) {
    return new RequestItemDTO(i.getServiceId(), i.getDescription(), i.getNote(), i.getQuantityHundredths());
  }

  public RequestItemEntity fromItemInput(
    Long garageId, Long requestId, RequestItemDTO in, String resolvedDescription, int sortOrder) {
    RequestItemEntity i = new RequestItemEntity();
    i.setGarageId(garageId);
    i.setRequestId(requestId);
    i.setServiceId(in.serviceId());
    // description is a snapshot: the service layer resolves it from the catalog for catalog items
    i.setDescription(resolvedDescription);
    i.setQuantityHundredths(in.quantityHundredths() == null ? 100 : in.quantityHundredths());
    i.setNote(TextUtils.trimToNull(in.note()));
    i.setSortOrder(sortOrder);
    return i;
  }

  public RequestDTO toDto(RequestEntity r, List<RequestItemEntity> items, QuoteEntity latest, boolean hasJob, boolean detail) {
    String displayStatus = r.getStatus() == RequestStatus.AWAITING_CUSTOMER && latest != null && latest.getStatus() == QuoteStatus.ACCEPTED && !hasJob ? "AWAITING_BOOKING" : r.getStatus().name();
    return new RequestDTO(r.getId(), r.getCustomerId(), r.getVehicleId(), latest == null ? null : latest.getId(), latest == null ? null : latest.getTotalCents(), r.getRequestNumber(), displayStatus, r.getCustomerNote(), detail ? r.getInternalNote() : null, r.getType(), r.getStatus(), r.getSource(), r.getContactChannel(), snapshots.toCustomerDto(r.getCustomerSnapshotJson()), snapshots.toVehicleDto(r.getVehicleSnapshotJson()), detail ? items.stream().map(this::toItemDto).toList() : null, r.getPreferredDate(), r.getPreferredBucket(), latest == null ? null : latest.getStatus(), r.getCreatedAt(), r.getClosedReason());
  }
}
