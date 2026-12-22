package com.tothemoon;

import com.tothemoon.entity.GarageServiceEntity;
import com.tothemoon.entity.JobItemEntity;
import com.tothemoon.entity.JobEntity;
import com.tothemoon.enums.JobItemStatus;
import java.util.List;
import com.tothemoon.util.PricingCalculator;
import com.tothemoon.util.PricingCalculator.Input;
import com.tothemoon.dto.common.PricingDTO.VatBreakdownDTO;
import com.tothemoon.enums.ItemUnit;
import com.tothemoon.enums.PricingType;
import com.tothemoon.mapper.JobMapper;
import com.tothemoon.mapper.SnapshotMapper;
import junit.framework.TestCase;

public class JobServicePricingTest extends TestCase {
  private final JobMapper mapper = new JobMapper(new SnapshotMapper());

  private JobItemEntity line(Long gross, Integer rate) {
    var item = new JobItemEntity();
    item.setDescription("Service");
    item.setUnitPriceCents(gross);
    item.setVatRateBp(rate);
    return item;
  }

  public void testMixedVatGroups() throws Exception {
    var cancelled = line(12300L, 2300);
    cancelled.setStatus(JobItemStatus.CANCELLED);
    var items = List.of(line(12300L, 2300), line(11350L, 1350), line(1230L, 2300),
      line(100L, 0), line(null, 2300), line(500L, null), cancelled);
    var summary = PricingCalculator.calculate(items.stream().map(i -> new Input(
      i.getUnitPriceCents(), i.getQuantityHundredths(), i.getVatRateBp(), i.getStatus() == JobItemStatus.CANCELLED)).toList());
    var job = mapper.toDto(new JobEntity(), items, List.of(), true, summary);
    assertTrue(job.pricing().priceIncomplete());
    assertNull(job.pricing().totalCents());
    assertNull(job.pricing().subtotalCents());
    assertNull(job.pricing().vatTotalCents());
    assertEquals(Long.valueOf(25480), job.pricing().pricedItemsTotalCents());
    assertEquals(List.of(new VatBreakdownDTO(2300, 11000, 2530, 13530),
      new VatBreakdownDTO(1350, 10000, 1350, 11350), new VatBreakdownDTO(0, 100, 0, 100)),
      job.pricing().vatBreakdown());
    var json = new com.fasterxml.jackson.databind.ObjectMapper().valueToTree(job);
    assertEquals(2300L, json.at("/items/0/lineVatCents").asLong());
    assertEquals(2530L, json.at("/pricing/vatBreakdown/0/vatCents").asLong());
  }

  public void testRoundingAndEmptyTotals() {
    var tiny = new Input(3L, 100, 2000, false);
    var result = PricingCalculator.calculate(List.of(tiny, tiny));
    assertEquals(Long.valueOf(0), result.vatTotalCents());
    assertEquals(Long.valueOf(6), result.subtotalCents());
    assertEquals(Long.valueOf(6), result.totalCents());
    assertNull(PricingCalculator.calculate(List.of()).totalCents());
    assertNull(PricingCalculator.calculate(List.of(new Input(150L, 100, 2300, true))).totalCents());
    assertEquals(Long.valueOf(0), PricingCalculator.calculate(List.of(new Input(0L, 100, 0, false))).totalCents());
  }

  public void testCatalogueDefaultsAndSnapshot() {
    var service = new GarageServiceEntity();
    service.setName("Tyre fitting");
    service.setUnit(ItemUnit.TYRE);
    service.setDefaultPriceCents(2500L);
    service.setDefaultVatRateBp(1350);
    service.setPricingType(PricingType.FIXED);
    var line = new JobItemEntity();
    line.setQuantityHundredths(200);
    mapper.applyServiceDefaults(line, service, PricingCalculator.cataloguePrice(service.getPricingType(), service.getDefaultPriceCents()));
    service.setDefaultPriceCents(3000L);
    assertEquals("Tyre fitting", line.getDescription());
    assertEquals(ItemUnit.TYRE, line.getUnit());
    assertEquals(Integer.valueOf(1350), line.getVatRateBp());
    assertEquals(Long.valueOf(5000), mapper.toItemDto(line, PricingCalculator.line(line.getUnitPriceCents(), line.getQuantityHundredths(), line.getVatRateBp())).lineTotalCents());
    for (var type : new PricingType[]{PricingType.FROM, PricingType.QUOTE_REQUIRED, PricingType.FREE}) {
      service.setPricingType(type);
      var other = new JobItemEntity();
      mapper.applyServiceDefaults(other, service, PricingCalculator.cataloguePrice(type, service.getDefaultPriceCents()));
      if (type == PricingType.FREE) assertEquals(Long.valueOf(0), other.getUnitPriceCents());
      else assertNull(other.getUnitPriceCents());
    }
  }
}
