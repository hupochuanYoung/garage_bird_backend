package com.tothemoon.access;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import com.tothemoon.repository.GarageRepository;
import org.aspectj.lang.JoinPoint;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;

/** Bind the actor to this transaction only, before any aggregate write. */
@Component
@Aspect
public class AuditContext {
  private final CurrentUser user;
  private final ObjectMapper json;

  public AuditContext(CurrentUser user, ObjectMapper json) {
    this.user = user;
    this.json = json;
  }

  @Before("execution(* com.tothemoon.repository.GarageRepository.lockOrThrow(..))")
  public void bind(JoinPoint call) {
    var actor = user.staffIdentity();
    Map<String, ?> identity = actor.isPresent()
        ? Map.of("type", "USER", "id", actor.get(), "snapshot", snapshot(actor.get()))
        : Map.of("type", "CUSTOMER");
    try {
      GarageRepository garages = (GarageRepository) call.getThis();
      garages.bindAuditActor(json.writeValueAsString(identity));
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Cannot record actor", e);
    }
  }

  public static Map<String,Object> snapshot(String actor) {
    return Map.of("name", actor, "schema_version", 1, "snapshot_at", Instant.now().toString());
  }
}
