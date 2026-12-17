package com.tothemoon.mapper;

import com.tothemoon.dto.job.JobDTO;
import com.tothemoon.dto.job.JobDTO.JobItemDTO;
import com.tothemoon.dto.job.JobDTO.JobStatusChangeDTO;
import com.tothemoon.dto.job.JobItemInputDTO;
import com.tothemoon.entity.JobEntity;
import com.tothemoon.entity.JobItemEntity;
import com.tothemoon.entity.JobStatusChangeEntity;
import com.tothemoon.enums.JobItemStatus;
import com.tothemoon.util.PricingCalculator;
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

  public JobItemDTO toItemDto(JobItemEntity i) {
    return new JobItemDTO(i.getId(), i.getServiceId(), i.getUnitPriceCents(), i.getUnitPriceCents() == null ? null : PricingCalculator.grossCents(i.getUnitPriceCents(), i.getQuantityHundredths()), i.getDescription(), i.getNote(), i.getItemType(), i.getQuantityHundredths(), i.getVatRateBp(), i.getUnit(), i.getStatus());
  }

  public JobStatusChangeDTO toStatusChangeDto(JobStatusChangeEntity c) {
    return new JobStatusChangeDTO(c.getFromStage(), c.getToStage(), c.getChangedAt(), c.getChangedBy(), c.getNote());
  }

  public JobItemEntity fromItemInput(Long garageId, Long jobId, JobItemInputDTO in, int sortOrder) {
    JobItemEntity i = new JobItemEntity();
    i.setGarageId(garageId);
    i.setJobId(jobId);
    applyItemInput(i, in);
    i.setSortOrder(sortOrder);
    return i;
  }

  /**
   * Unknown price stays NULL (not 0); status is changed through dedicated operations only.
   */
  public void applyItemInput(JobItemEntity i, JobItemInputDTO in) {
    i.setServiceId(in.serviceId());
    i.setDescription(TextUtils.trimToNull(in.description()));
    if (in.itemType() != null) i.setItemType(in.itemType());
    i.setQuantityHundredths(in.quantityHundredths() == null ? 100 : in.quantityHundredths());
    if (in.unit() != null) i.setUnit(in.unit());
    i.setUnitPriceCents(in.unitPriceCents());
    i.setVatRateBp(in.vatRateBp());
    i.setNote(TextUtils.trimToNull(in.note()));
  }

  public JobDTO toDto(JobEntity j, List<JobItemEntity> items, List<JobStatusChangeEntity> timeline, boolean detail) {
    List<JobItemEntity> live = items.stream().filter(i -> i.getStatus() != JobItemStatus.CANCELLED).toList();
    boolean incomplete = live.stream().anyMatch(i -> i.getUnitPriceCents() == null || i.getVatRateBp() == null);
    long priced = pricedTotal(live);
    return new JobDTO(j.getId(), j.getRequestId(), j.getQuoteId(), j.getCustomerId(), j.getVehicleId(), incomplete || live.isEmpty() ? null : priced, j.getFinalPriceCents(), priced, j.getJobNumber(), serviceSummary(live), j.getCurrency(), j.getCustomerNote(), detail ? j.getInternalNote() : null, j.getCancellationReason(), snapshots.toCustomerDto(j.getCustomerSnapshotJson()), snapshots.toVehicleDto(j.getVehicleSnapshotJson()), j.getStage(), j.getScheduledDate(), j.getScheduledBucket(), j.getEstimatedMinutes(), j.getOdometerValue(), j.getOdometerUnit(), j.getHoldReason(), incomplete, detail ? items.stream().map(this::toItemDto).toList() : null, detail ? timeline.stream().map(this::toStatusChangeDto).toList() : null);
  }

  /**
   * Sum of priced, non-cancelled items; only meaningful as a complete total when none are unpriced.
   */
  public long pricedTotal(List<JobItemEntity> items) {
    return items.stream()
      .filter(i -> i.getStatus() != JobItemStatus.CANCELLED && i.getUnitPriceCents() != null)
      .mapToLong(i -> PricingCalculator.grossCents(i.getUnitPriceCents(), i.getQuantityHundredths()))
      .sum();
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
