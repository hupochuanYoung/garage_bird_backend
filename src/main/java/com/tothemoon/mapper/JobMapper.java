package com.tothemoon.mapper;

import com.tothemoon.dto.*;
import com.tothemoon.entity.*;
import com.tothemoon.enums.JobItemStatus;
import com.tothemoon.util.PricingCalculator;
import com.tothemoon.util.TextUtils;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class JobMapper {

  private final SnapshotMapper snapshots;

  public JobMapper(SnapshotMapper snapshots) {
    this.snapshots = snapshots;
  }

  public JobItemDTO toItemDto(JobItemEntity i) {
    Long line =
        i.getUnitPriceCents() == null
            ? null
            : PricingCalculator.grossCents(i.getUnitPriceCents(), i.getQuantityHundredths());
    return new JobItemDTO(
        i.getId(),
        i.getServiceId(),
        i.getDescription(),
        i.getItemType(),
        i.getQuantityHundredths(),
        i.getUnit(),
        i.getUnitPriceCents(),
        i.getVatRateBp(),
        line,
        i.getStatus(),
        i.getNote());
  }

  public JobStatusChangeDTO toStatusChangeDto(JobStatusChangeEntity c) {
    return new JobStatusChangeDTO(
        c.getFromStage(), c.getToStage(), c.getChangedAt(), c.getChangedBy(), c.getNote());
  }

  public JobItemEntity fromItemInput(Long garageId, Long jobId, JobItemInputDTO in, int sortOrder) {
    JobItemEntity i = new JobItemEntity();
    i.setGarageId(garageId);
    i.setJobId(jobId);
    applyItemInput(i, in);
    i.setSortOrder(sortOrder);
    return i;
  }

  /** Unknown price stays NULL (not 0); status is changed through dedicated operations only. */
  public void applyItemInput(JobItemEntity i, JobItemInputDTO in) {
    i.setServiceId(in.serviceId());
    i.setDescription(TextUtils.trimToNull(in.description()));
    i.setItemType(in.itemType());
    i.setQuantityHundredths(in.quantityHundredths());
    i.setUnit(in.unit());
    i.setUnitPriceCents(in.unitPriceCents());
    i.setVatRateBp(in.vatRateBp());
    i.setNote(TextUtils.trimToNull(in.note()));
  }

  /**
   * List row. Contact and vehicle come from the current profiles (joined by the caller); items are
   * loaded in one batch by the caller. Estimated total is null when any live item is unpriced.
   */
  public JobSummaryDTO toSummary(
      JobEntity j, CustomerEntity customer, VehicleEntity vehicle, List<JobItemEntity> items) {
    List<JobItemEntity> live = items.stream().filter(i -> i.getStatus() != JobItemStatus.CANCELLED).toList();
    boolean incomplete = live.stream().anyMatch(i -> i.getUnitPriceCents() == null);
    Long total = incomplete || live.isEmpty() ? null : pricedTotal(live);
    return new JobSummaryDTO(
        j.getId(),
        j.getJobNumber(),
        j.getCustomerId(),
        customer == null ? null : customer.getName(),
        customer == null ? null : customer.getPhone(),
        j.getVehicleId(),
        vehicle == null ? null : vehicle.getRegNumber(),
        vehicle == null ? null : vehicle.getMake(),
        vehicle == null ? null : vehicle.getModel(),
        serviceSummary(live),
        j.getStage(),
        j.getScheduledDate(),
        j.getScheduledBucket(),
        total,
        incomplete,
        j.getFinalPriceCents(),
        j.getCurrency());
  }

  public JobDetailDTO toDetail(
      JobEntity j,
      CustomerEntity customer,
      VehicleEntity vehicle,
      List<JobItemEntity> items,
      List<JobStatusChangeEntity> timeline) {
    return new JobDetailDTO(
        toSummary(j, customer, vehicle, items),
        j.getRequestId(),
        j.getQuoteId(),
        snapshots.toCustomerDto(j.getCustomerSnapshotJson()),
        snapshots.toVehicleDto(j.getVehicleSnapshotJson()),
        j.getEstimatedMinutes(),
        j.getOdometerValue(),
        j.getOdometerUnit(),
        j.getHoldReason(),
        j.getCustomerNote(),
        j.getInternalNote(),
        items.stream().map(this::toItemDto).toList(),
        timeline.stream().map(this::toStatusChangeDto).toList(),
        j.getCancellationReason());
  }

  /** Sum of priced, non-cancelled items; only meaningful as a complete total when none are unpriced. */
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
