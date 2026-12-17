package com.tothemoon.mapper;

import com.tothemoon.dto.*;
import com.tothemoon.entity.VehicleEntity;
import com.tothemoon.util.TextUtils;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class VehicleMapper {

  public VehicleSummaryDTO toSummary(VehicleEntity v) {
    return new VehicleSummaryDTO(
        v.getId(),
        v.getRegNumber(),
        v.getRegCountry(),
        v.getMake(),
        v.getModel(),
        v.getYear(),
        v.getVariant(),
        v.getFuelType(),
        v.getEngineSizeCc(),
        v.getTransmission(),
        v.getColor());
  }

  public VehicleDetailDTO toDetail(VehicleEntity v, List<CustomerSummaryDTO> linkedCustomers) {
    return new VehicleDetailDTO(
        toSummary(v),
        v.getVin(),
        v.getLastOdometerValue(),
        v.getLastOdometerUnit(),
        v.getNctDueDate(),
        v.getLastServiceDate(),
        v.getInternalNote(),
        linkedCustomers);
  }

  public VehicleEntity fromCreate(Long garageId, VehicleInputDTO in) {
    VehicleEntity v = new VehicleEntity();
    v.setGarageId(garageId);
    apply(
        v, in.regNumber(), in.regCountry(), in.vin(), in.make(), in.model(), in.variant(), in.year(),
        in.fuelType(), in.engineSizeCc(), in.transmission(), in.color(),
        in.nctDueDate(), in.lastServiceDate(), in.internalNote());
    return v;
  }

  public void applyUpdate(VehicleEntity v, VehicleInputDTO in) {
    apply(
        v, in.regNumber(), in.regCountry(), in.vin(), in.make(), in.model(), in.variant(), in.year(),
        in.fuelType(), in.engineSizeCc(), in.transmission(), in.color(), in.nctDueDate(),
        in.lastServiceDate(), in.internalNote());
  }

  private void apply(
      VehicleEntity v,
      String regNumber,
      String regCountry,
      String vin,
      String make,
      String model,
      String variant,
      Integer year,
      com.tothemoon.enums.FuelType fuel,
      Integer engineCc,
      com.tothemoon.enums.Transmission transmission,
      String color,
      java.time.LocalDate nctDue,
      java.time.LocalDate lastService,
      String note) {
    v.setRegNumber(TextUtils.trimToNull(regNumber));
    // normalized value is server generated, never client supplied
    v.setRegNumberNormalized(TextUtils.normalizeReg(regNumber));
    String country = TextUtils.trimToNull(regCountry);
    v.setRegCountry(country == null ? "IE" : country.toUpperCase());
    String cleanVin = TextUtils.trimToNull(vin);
    v.setVin(cleanVin == null ? null : cleanVin.toUpperCase());
    v.setMake(TextUtils.trimToNull(make));
    v.setModel(TextUtils.trimToNull(model));
    v.setVariant(TextUtils.trimToNull(variant));
    v.setYear(year);
    v.setFuelType(fuel);
    v.setEngineSizeCc(engineCc);
    v.setTransmission(transmission);
    v.setColor(TextUtils.trimToNull(color));
    v.setNctDueDate(nctDue);
    v.setLastServiceDate(lastService);
    v.setInternalNote(TextUtils.trimToNull(note));
  }

  /** Full vehicle snapshot for JOB.vehicle_snapshot_json (spec section 8). Internal use only. */
  public Map<String, Object> toSnapshotJson(VehicleEntity v, Instant snapshotAt) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("schema_version", 1);
    m.put("snapshot_at", snapshotAt.toString());
    m.put("id", v.getId());
    m.put("garage_id", v.getGarageId());
    m.put("reg_number", v.getRegNumber());
    m.put("reg_number_normalized", v.getRegNumberNormalized());
    m.put("reg_country", v.getRegCountry());
    m.put("vin", v.getVin());
    m.put("make", v.getMake());
    m.put("model", v.getModel());
    m.put("variant", v.getVariant());
    m.put("year", v.getYear());
    m.put("fuel_type", v.getFuelType() == null ? null : v.getFuelType().name());
    m.put("engine_size_cc", v.getEngineSizeCc());
    m.put("transmission", v.getTransmission() == null ? null : v.getTransmission().name());
    m.put("color", v.getColor());
    m.put("last_odometer_value", v.getLastOdometerValue());
    m.put("last_odometer_unit", v.getLastOdometerUnit() == null ? null : v.getLastOdometerUnit().name());
    m.put("nct_due_date", v.getNctDueDate() == null ? null : v.getNctDueDate().toString());
    m.put("last_service_date", v.getLastServiceDate() == null ? null : v.getLastServiceDate().toString());
    m.put("internal_note", v.getInternalNote());
    m.put("created_at", v.getCreatedAt() == null ? null : v.getCreatedAt().toString());
    m.put("updated_at", v.getUpdatedAt() == null ? null : v.getUpdatedAt().toString());
    return m;
  }
}
