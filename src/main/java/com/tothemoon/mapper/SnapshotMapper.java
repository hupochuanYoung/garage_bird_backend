package com.tothemoon.mapper;

import com.tothemoon.dto.common.ContactDTO;
import com.tothemoon.dto.common.VehicleIdentityDTO;
import com.tothemoon.enums.FuelType;
import com.tothemoon.enums.Transmission;
import org.springframework.stereotype.Component;

import com.tothemoon.dto.service.ServiceDTO.ServiceSnapshot;
import com.tothemoon.enums.PricingType;
import com.tothemoon.enums.ServiceCategory;
import com.tothemoon.enums.ItemUnit;
import com.tothemoon.enums.ServiceOrigin;
import java.time.Instant;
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

  public static ServiceSnapshot toServiceDto(Map<String, Object> json) {
    if (json == null) return null;
    return new ServiceSnapshot(intVal(json.get("schema_version")), Instant.parse(str(json.get("snapshot_at"))),
        str(json.get("name")), ServiceCategory.valueOf(str(json.get("category"))),
        PricingType.valueOf(str(json.get("pricing_type"))), intVal(json.get("estimated_minutes")),
        longVal(json.get("id")), str(json.get("description")), enumVal(ServiceOrigin.class, json.get("origin")),
        longVal(json.get("default_price_cents")), intVal(json.get("default_vat_rate_bp")),
        enumVal(ItemUnit.class, json.get("unit")), intVal(json.get("sort_order")), (Boolean) json.get("active"),
        (Boolean) json.get("visible_online"), (Boolean) json.get("bookable_online"));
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
