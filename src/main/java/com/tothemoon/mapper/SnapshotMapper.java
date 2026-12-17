package com.tothemoon.mapper;

import com.tothemoon.dto.CustomerSummaryDTO;
import com.tothemoon.dto.VehicleSummaryDTO;
import com.tothemoon.enums.ContactChannel;
import com.tothemoon.enums.FuelType;
import com.tothemoon.enums.Transmission;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Reads stored snapshot JSON into safe API DTOs by picking explicit keys, so internal notes,
 * consent data and other stored fields never leak. Tolerates missing keys and {} (SPAM).
 */
@Component
public class SnapshotMapper {

  public CustomerSummaryDTO toCustomerDto(Map<String, Object> json) {
    if (json == null) json = Map.of();
    return new CustomerSummaryDTO(
        longVal(json.get("id")),
        str(json.get("name")),
        str(json.get("phone")),
        str(json.get("email")),
        enumVal(ContactChannel.class, json.get("preferred_contact")));
  }

  public VehicleSummaryDTO toVehicleDto(Map<String, Object> json) {
    if (json == null) json = Map.of();
    return new VehicleSummaryDTO(
        longVal(json.get("id")),
        str(json.get("reg_number")),
        str(json.get("reg_country")),
        str(json.get("make")),
        str(json.get("model")),
        intVal(json.get("year")),
        str(json.get("variant")),
        enumVal(FuelType.class, json.get("fuel_type")),
        intVal(json.get("engine_size_cc")),
        enumVal(Transmission.class, json.get("transmission")),
        str(json.get("color")));
  }

  private static String str(Object o) {
    return o == null ? null : o.toString();
  }

  private static Long longVal(Object o) {
    return o instanceof Number n ? n.longValue() : null;
  }

  private static Integer intVal(Object o) {
    return o instanceof Number n ? n.intValue() : null;
  }

  private static <E extends Enum<E>> E enumVal(Class<E> type, Object o) {
    if (o == null) return null;
    try {
      return Enum.valueOf(type, o.toString());
    } catch (IllegalArgumentException ex) {
      return null;
    }
  }
}
