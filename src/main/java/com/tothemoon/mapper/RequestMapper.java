package com.tothemoon.mapper;

import com.tothemoon.dto.RequestDetailDTO;
import com.tothemoon.dto.RequestItemDTO;
import com.tothemoon.dto.RequestItemInputDTO;
import com.tothemoon.dto.QuoteSummaryDTO;
import com.tothemoon.entity.RequestEntity;
import com.tothemoon.entity.RequestItemEntity;
import com.tothemoon.enums.QuoteStatus;
import com.tothemoon.enums.RequestStatus;
import com.tothemoon.util.TextUtils;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class RequestMapper {

  private final SnapshotMapper snapshots;

  public RequestMapper(SnapshotMapper snapshots) {
    this.snapshots = snapshots;
  }

  public RequestItemDTO toItemDto(RequestItemEntity i) {
    return new RequestItemDTO(
        i.getId(), i.getServiceId(), i.getDescription(), i.getQuantityHundredths(), i.getNote());
  }

  public RequestItemEntity fromItemInput(
      Long garageId, Long requestId, RequestItemInputDTO in, String resolvedDescription, int sortOrder) {
    RequestItemEntity i = new RequestItemEntity();
    i.setGarageId(garageId);
    i.setRequestId(requestId);
    i.setServiceId(in.serviceId());
    // description is a snapshot: the service layer resolves it from the catalog for catalog items
    i.setDescription(resolvedDescription);
    i.setQuantityHundredths(in.quantityHundredths());
    i.setNote(TextUtils.trimToNull(in.note()));
    i.setSortOrder(sortOrder);
    return i;
  }

  /** Staff detail view; `items` and `quotes` are supplied by the service (no lazy graphs here). */
  public RequestDetailDTO toDetail(
      RequestEntity r, List<RequestItemEntity> items, List<QuoteSummaryDTO> quotes, boolean hasJob) {
    return new RequestDetailDTO(
        r.getId(),
        r.getRequestNumber(),
        r.getType(),
        r.getStatus(),
        displayStatus(r, quotes, hasJob),
        r.getSource(),
        r.getCustomerId(),
        r.getVehicleId(),
        snapshots.toCustomerDto(r.getCustomerSnapshotJson()),
        snapshots.toVehicleDto(r.getVehicleSnapshotJson()),
        items.stream().map(this::toItemDto).toList(),
        r.getPreferredDate(),
        r.getPreferredBucket(),
        r.getCustomerNote(),
        r.getInternalNote(),
        quotes,
        r.getCreatedAt());
  }

  /** AWAITING_BOOKING is derived (accepted quote and no job), never persisted. */
  public String displayStatus(RequestEntity r, List<QuoteSummaryDTO> quotes, boolean hasJob) {
    boolean accepted = quotes.stream().anyMatch(q -> q.status() == QuoteStatus.ACCEPTED);
    if (r.getStatus() == RequestStatus.AWAITING_CUSTOMER && accepted && !hasJob) {
      return "AWAITING_BOOKING";
    }
    return r.getStatus().name();
  }
}
