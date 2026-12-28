package com.tothemoon.service;

import com.tothemoon.access.CurrentUser;
import com.tothemoon.repository.GarageRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

import static com.tothemoon.util.Preconditions.*;
import static org.springframework.http.HttpStatus.FORBIDDEN;

@Service
public class SoftDeleteService {
  public enum Target { CUSTOMER, VEHICLE, GARAGE_SERVICE, REQUEST, QUOTE, JOB }

  private final GarageRepository garages;
  private final JdbcTemplate db;
  private final CurrentUser user;

  public SoftDeleteService(GarageRepository garages, JdbcTemplate db, CurrentUser user) {
    this.garages = garages;
    this.db = db;
    this.user = user;
  }

  @Transactional
  public void delete(long garageId, Target target, List<Long> ids) {
    if (!user.isAdmin(garageId)) throw new ResponseStatusException(FORBIDDEN);
    require(!ids.isEmpty() && ids.size() <= 100 && ids.stream().allMatch(id -> id != null && id > 0)
        && new HashSet<>(ids).size() == ids.size(), "Expected 1–100 distinct positive ids");
    garages.lockOrThrow(garageId);
    String table = target.name().toLowerCase(Locale.ROOT);
    String scope = " where garage_id=? and id=? and deleted_at is null";
    String visibility = target == Target.QUOTE
        ? " and exists(select 1 from request r where r.id=quote.request_id and r.deleted_at is null)" : "";
    List<Long> ordered = ids.stream().sorted().toList();
    var conflicts = new ArrayList<Map<String,Object>>();
    for (long id : ordered) {
      var rows = db.queryForList("select * from " + table + scope + visibility + " for update", garageId, id);
      if (rows.isEmpty()) throw missing();
      String reason = blocker(target, garageId, id, rows.get(0));
      if (reason != null) conflicts.add(Map.of("id", id, "reason", reason));
    }
    if (!conflicts.isEmpty()) throw new BusinessConflict("DELETE_CONFLICT", "Records have business history")
        .with("conflicts", conflicts);
    for (long id : ordered) {
      if (db.update("update " + table + " set deleted_at=current_timestamp" + scope, garageId, id) != 1)
        throw new BusinessConflict("DELETE_CONFLICT", "Concurrent change");
    }
  }

  private boolean exists(String query, long garage, long id) {
    return Boolean.TRUE.equals(db.queryForObject("select exists(select 1 from " + query + ")", Boolean.class, garage, id));
  }

  private String blocker(Target target, long g, long id, Map<String,Object> row) {
    switch (target) {
      case CUSTOMER, VEHICLE -> {
        String key = target == Target.CUSTOMER ? "customer_id" : "vehicle_id";
        String where = " where garage_id=? and " + key + "=?";
        if (exists("request" + where, g, id)) return "HAS_REQUESTS";
        if (exists("job" + where, g, id)) return "HAS_JOBS";
        if (exists("customer_vehicle" + where + " and ended_at is not null", g, id)) return "HAS_LINK_HISTORY";
      }
      case GARAGE_SERVICE -> {
        if (!"GARAGE_CUSTOM".equals(row.get("origin"))) return "INVALID_STATE";
        for (String line : List.of("request_item", "quote_item", "job_item"))
          if (exists(line + " where garage_id=? and service_id=?", g, id)) return "RESOURCE_IN_USE";
      }
      case REQUEST -> {
        if (exists("job where garage_id=? and request_id=?", g, id)) return "HAS_JOBS";
        if (!"PENDING".equals(row.get("status")) && !("CLOSED".equals(row.get("status"))
            && Set.of("SPAM","DUPLICATE").contains(String.valueOf(row.get("closed_reason"))))) return "INVALID_STATE";
        for (var quote : db.queryForList("select * from quote where garage_id=? and request_id=? and deleted_at is null", g, id)) {
          String reason = blocker(Target.QUOTE, g, ((Number) quote.get("id")).longValue(), quote);
          if (reason != null) return reason;
        }
      }
      case QUOTE -> {
        if (row.get("first_published_at") != null || row.get("published_at") != null) return "QUOTE_PUBLISHED";
        if (!"DRAFT".equals(row.get("status"))) return "INVALID_STATE";
        if (exists("job where garage_id=? and quote_id=?",g,id)) return "HAS_JOBS";
        if (exists("quote_item q join job_item j on j.quote_item_id=q.id where q.garage_id=? and q.quote_id=?",g,id))
          return "RESOURCE_IN_USE";
      }
      case JOB -> {
        if (!"BOOKED".equals(row.get("stage")) || row.get("request_id") != null || row.get("quote_id") != null
            || row.get("idempotency_key") == null || row.get("final_price_cents") != null) return "INVALID_STATE";
        if (!Boolean.TRUE.equals(db.queryForObject("""
            select count(*)=1 and bool_and(from_stage is null and to_stage='BOOKED')
            from job_status_change where garage_id=? and job_id=?
            """, Boolean.class, g, id)) || exists("job_item where garage_id=? and job_id=? and status<>'PENDING'",g,id))
          return "WORK_STARTED";
      }
    }
    return null;
  }
}
