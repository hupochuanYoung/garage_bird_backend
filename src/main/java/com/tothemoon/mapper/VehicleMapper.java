package com.tothemoon.mapper;

import com.tothemoon.dto.vehicle.VehicleDTO;
import com.tothemoon.entity.VehicleEntity;
import com.tothemoon.util.TextUtils;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

@Component
public class VehicleMapper {
  public VehicleDTO toDto(VehicleEntity vehicle, List<VehicleDTO.CustomerLink> customers) {
    return new VehicleDTO(vehicle.getId(), vehicle.getRegNumber(), vehicle.getRegCountry(), vehicle.getVin(), vehicle.getMake(), vehicle.getModel(), vehicle.getVariant(), vehicle.getColor(), customers != null ? vehicle.getInternalNote() : null, vehicle.getYear(), vehicle.getEngineSizeCc(), vehicle.getLastOdometerValue(), vehicle.getFuelType(), vehicle.getTransmission(), vehicle.getLastOdometerUnit(), vehicle.getNctDueDate(), vehicle.getLastServiceDate(), customers, vehicle.getDeletedAt() != null, vehicle.getDeletedAt());
  }

  public VehicleEntity fromCreate(Long garageId, VehicleDTO in) {
    VehicleEntity vehicle = new VehicleEntity();
    vehicle.setGarageId(garageId);
    apply(
      vehicle, in.regNumber(), in.regCountry(), in.vin(), in.make(), in.model(), in.variant(), in.year(),
      in.fuelType(), in.engineSizeCc(), in.transmission(), in.color(),
      in.nctDueDate(), in.lastServiceDate(), in.internalNote());
    return vehicle;
  }

  public void applyUpdate(VehicleEntity vehicle, VehicleDTO in) {
    apply(
      vehicle, in.regNumber(), in.regCountry(), in.vin(), in.make(), in.model(), in.variant(), in.year(),
      in.fuelType(), in.engineSizeCc(), in.transmission(), in.color(), in.nctDueDate(),
      in.lastServiceDate(), in.internalNote());
  }

  private void apply(
    VehicleEntity vehicle,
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
    vehicle.setRegNumber(TextUtils.trimToNull(regNumber));
    // normalized value is server generated, never client supplied
    vehicle.setRegNumberNormalized(TextUtils.normalizeReg(regNumber));
    String country = TextUtils.trimToNull(regCountry);
    vehicle.setRegCountry(country == null ? "IE" : country.toUpperCase());
    String cleanVin = TextUtils.trimToNull(vin);
    vehicle.setVin(cleanVin == null ? null : cleanVin.toUpperCase());
    vehicle.setMake(TextUtils.trimToNull(make));
    vehicle.setModel(TextUtils.trimToNull(model));
    vehicle.setVariant(TextUtils.trimToNull(variant));
    vehicle.setYear(year);
    vehicle.setFuelType(fuel);
    vehicle.setEngineSizeCc(engineCc);
    vehicle.setTransmission(transmission);
    vehicle.setColor(TextUtils.trimToNull(color));
    vehicle.setNctDueDate(nctDue);
    vehicle.setLastServiceDate(lastService);
    vehicle.setInternalNote(TextUtils.trimToNull(note));
  }

  /**
   * Full vehicle snapshot for JOB.vehicle_snapshot_json (spec section 8). Internal use only.
   */
  public Map<String, Object> toSnapshotJson(VehicleEntity vehicle, Instant snapshotAt) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("schema_version", 1);
    snapshot.put("snapshot_at", snapshotAt.toString());
    snapshot.put("id", vehicle.getId());
    snapshot.put("garage_id", vehicle.getGarageId());
    snapshot.put("reg_number", vehicle.getRegNumber());
    snapshot.put("reg_number_normalized", vehicle.getRegNumberNormalized());
    snapshot.put("reg_country", vehicle.getRegCountry());
    snapshot.put("vin", vehicle.getVin());
    snapshot.put("make", vehicle.getMake());
    snapshot.put("model", vehicle.getModel());
    snapshot.put("variant", vehicle.getVariant());
    snapshot.put("year", vehicle.getYear());
    snapshot.put("fuel_type", vehicle.getFuelType() == null ? null : vehicle.getFuelType().name());
    snapshot.put("engine_size_cc", vehicle.getEngineSizeCc());
    snapshot.put("transmission", vehicle.getTransmission() == null ? null : vehicle.getTransmission().name());
    snapshot.put("color", vehicle.getColor());
    snapshot.put("last_odometer_value", vehicle.getLastOdometerValue());
    snapshot.put("last_odometer_unit", vehicle.getLastOdometerUnit() == null ? null : vehicle.getLastOdometerUnit().name());
    snapshot.put("nct_due_date", vehicle.getNctDueDate() == null ? null : vehicle.getNctDueDate().toString());
    snapshot.put("last_service_date", vehicle.getLastServiceDate() == null ? null : vehicle.getLastServiceDate().toString());
    snapshot.put("internal_note", vehicle.getInternalNote());
    snapshot.put("created_at", vehicle.getCreatedAt() == null ? null : vehicle.getCreatedAt().toString());
    snapshot.put("updated_at", vehicle.getUpdatedAt() == null ? null : vehicle.getUpdatedAt().toString());
    return snapshot;
  }
}
