package com.tothemoon.access;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;

/** Bind the actor to this transaction only, before any aggregate write. */
@Component
@Aspect
public class AuditContext {
  private final JdbcTemplate db;
  private final CurrentUser user;
  private final ObjectMapper json;

  public AuditContext(JdbcTemplate db, CurrentUser user, ObjectMapper json) {
    this.db = db;
    this.user = user;
    this.json = json;
  }

  @Before("execution(* com.tothemoon.repository.GarageRepository.lockOrThrow(..))")
  public void bind() {
    var actor = user.staffIdentity();
    Map<String, ?> identity = actor.isPresent()
        ? Map.of("type", "USER", "id", actor.get(), "snapshot", snapshot(actor.get()))
        : Map.of("type", "CUSTOMER");
    try {
      db.queryForObject("select set_config('garage.actor', ?, true)", String.class,
          json.writeValueAsString(identity));
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Cannot record actor", e);
    }
  }

  public static Map<String,Object> snapshot(String actor) {
    return Map.of("name", actor, "schema_version", 1, "snapshot_at", Instant.now().toString());
  }
}
