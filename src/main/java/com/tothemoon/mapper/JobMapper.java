package com.tothemoon.mapper;

import com.tothemoon.dto.job.JobDTO;
import com.tothemoon.dto.quote.QuoteDTO.QuoteItemDTO;
import com.tothemoon.dto.job.JobDTO.JobItemDTO;
import com.tothemoon.dto.job.JobDTO.JobStatusChangeDTO;
import com.tothemoon.entity.GarageServiceEntity;
import com.tothemoon.entity.JobEntity;
import com.tothemoon.entity.JobItemEntity;
import com.tothemoon.entity.JobStatusChangeEntity;
import com.tothemoon.enums.JobItemStatus;
import com.tothemoon.util.PricingCalculator.LineAmounts;
import com.tothemoon.util.PricingCalculator.Summary;
import java.util.stream.IntStream;
import com.tothemoon.util.TextUtils;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

@Component
public class JobMapper {
  private final SnapshotMapper snapshots;

  public JobMapper(SnapshotMapper snapshots) {
    this.snapshots = snapshots;
  }

  public JobItemDTO toItemDto(JobItemEntity i, LineAmounts amounts) {
    return new JobItemDTO(i.getId(), i.getServiceId(), SnapshotMapper.toServiceDto(i.getServiceSnapshot()), i.getUnitPriceCents(), amounts.grossCents(), amounts.vatCents(), i.getDescription(), i.getNote(), i.getItemType(), i.getQuantityHundredths(), i.getVatRateBp(), i.getUnit(), i.getStatus(), i.getDeletedAt() != null, i.getDeletedAt());
  }

  public JobStatusChangeDTO toStatusChangeDto(JobStatusChangeEntity c) {
    return new JobStatusChangeDTO(c.getId(), c.getFromStage(), c.getToStage(), c.getChangedAt(), c.getChangedBy(), c.getNote());
  }

  public JobItemEntity fromPublishedItem(Long garageId, Long jobId, QuoteItemDTO sourceItem, int sortOrder) {
    var jobItem = new JobItemEntity();
    jobItem.setGarageId(garageId);
    jobItem.setJobId(jobId);
    jobItem.setQuoteItemId(sourceItem.id());
    jobItem.setServiceId(sourceItem.serviceId());
    jobItem.setDescription(sourceItem.description());
    jobItem.setServiceSnapshot(QuoteMapper.serviceSnapshot(sourceItem));
    jobItem.setQuantityHundredths(sourceItem.quantityHundredths());
    jobItem.setUnit(sourceItem.unit());
    jobItem.setUnitPriceCents(sourceItem.unitPriceCents());
    jobItem.setVatRateBp(sourceItem.vatRateBp());
    jobItem.setSortOrder(sortOrder);
    return jobItem;
  }

  public JobItemEntity fromItemInput(Long garageId, Long jobId, JobItemDTO in, int sortOrder) {
    JobItemEntity jobItem = new JobItemEntity();
    jobItem.setGarageId(garageId);
    jobItem.setJobId(jobId);
    applyItemInput(jobItem, in);
    jobItem.setSortOrder(sortOrder);
    return jobItem;
  }

  /**
   * New lines start pending. An unknown price remains NULL.
   */
  private void applyItemInput(JobItemEntity i, JobItemDTO in) {
    i.setServiceId(in.serviceId());
    i.setDescription(TextUtils.trimToNull(in.description()));
    if (in.itemType() != null) i.setItemType(in.itemType());
    i.setQuantityHundredths(in.quantityHundredths() == null ? 100 : in.quantityHundredths());
    if (in.unit() != null) i.setUnit(in.unit());
    i.setUnitPriceCents(in.unitPriceCents());
    i.setVatRateBp(in.vatRateBp());
    i.setNote(TextUtils.trimToNull(in.note()));
  }

  /** Snapshot catalogue values once. A starting price is not a confirmed charge. */
  public void applyServiceDefaults(JobItemEntity item, GarageServiceEntity service, Long price) {
    if (TextUtils.trimToNull(item.getDescription()) == null) item.setDescription(service.getName());
    item.setUnit(service.getUnit());
    if (item.getVatRateBp() == null) item.setVatRateBp(service.getDefaultVatRateBp());
    if (item.getUnitPriceCents() == null) item.setUnitPriceCents(price);
  }

  public JobDTO toDto(JobEntity j, List<JobItemEntity> items, List<JobStatusChangeEntity> timeline, boolean detail, Summary pricing) {
    List<JobItemEntity> live = items.stream().filter(i -> i.getStatus() != JobItemStatus.CANCELLED).toList();
    var lines = detail ? IntStream.range(0, items.size())
      .mapToObj(index -> toItemDto(items.get(index), pricing.lines().get(index))).toList() : null;
    return new JobDTO(j.getId(), j.getQuoteId(), j.getQuotedRevision(), j.getCustomerId(), j.getVehicleId(), PricingMapper.job(pricing, detail), j.getFinalPriceCents(), j.getJobNumber(), serviceSummary(live), j.getCurrency(), j.getCustomerNote(), detail ? j.getInternalNote() : null, j.getCancellationReason(), snapshots.toCustomerDto(j.getCustomerSnapshot()), snapshots.toVehicleDto(j.getVehicleSnapshot()), j.getStage(), j.getScheduledDate(), j.getScheduledBucket(), j.getEstimatedMinutes(), j.getOdometerValue(), j.getOdometerUnit(), j.getItemsVersion(), lines, detail ? timeline.stream().map(this::toStatusChangeDto).toList() : null, j.getDeletedAt() != null, j.getDeletedAt());
  }

  private String serviceSummary(List<JobItemEntity> live) {
    return live.stream()
      .map(i -> i.getQuantityHundredths() == 100
        ? i.getDescription()
        : i.getDescription() + " x" + stripQty(i.getQuantityHundredths()))
      .collect(Collectors.joining(", "));
  }

  private String stripQty(int hundredths) {
    return hundredths % 100 == 0 ? String.valueOf(hundredths / 100) : String.format("%.2f", hundredths / 100.0);
  }
}
