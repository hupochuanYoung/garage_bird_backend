package com.tothemoon.mapper;

import com.tothemoon.dto.common.ContactDTO;
import com.tothemoon.dto.common.VehicleIdentityDTO;
import com.tothemoon.enums.FuelType;
import com.tothemoon.enums.Transmission;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class SnapshotMapper {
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

  public ContactDTO toCustomerDto(Map<String, Object> json) {
    if (json == null) json = Map.of();
    return new ContactDTO(str(json.get("name")), str(json.get("phone")), str(json.get("email")));
  }

  public VehicleIdentityDTO toVehicleDto(Map<String, Object> json) {
    if (json == null) json = Map.of();
    return new VehicleIdentityDTO(str(json.get("reg_number")), str(json.get("reg_country")), str(json.get("make")), str(json.get("model")), str(json.get("variant")), str(json.get("vin")), intVal(json.get("year")), intVal(json.get("engine_size_cc")), enumVal(FuelType.class, json.get("fuel_type")), enumVal(Transmission.class, json.get("transmission")));
  }
}
