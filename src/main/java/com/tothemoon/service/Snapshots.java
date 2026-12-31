package com.tothemoon.service;

import com.tothemoon.entity.GarageEntity;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

final class Snapshots {
  private Snapshots() {}

  static Map<String,Object> at(Map<String,Object> source, Instant time) {
    var copy = new LinkedHashMap<String,Object>();
    if (source != null) copy.putAll(source);
    copy.put("schema_version", 1);
    copy.put("snapshot_at", time.toString());
    return copy;
  }

  static Map<String,Object> garage(GarageEntity g, Instant time) {
    var copy = at(null, time);
    copy.put("id", g.getId());
    copy.put("name", g.getName());
    copy.put("phone", g.getPhone());
    copy.put("email", g.getEmail());
    copy.put("address_line1", g.getAddressLine1());
    copy.put("address_line2", g.getAddressLine2());
    copy.put("city", g.getCity());
    copy.put("county", g.getCounty());
    copy.put("eircode", g.getEircode());
    copy.put("currency", g.getCurrency());
    copy.put("timezone", g.getTimezone());
    copy.put("labour_rate_cents", g.getLabourRateCents());
    return copy;
  }
}
