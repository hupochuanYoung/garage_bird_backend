package com.tothemoon.access;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tothemoon.repository.AuditRepository;
import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Table;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.event.service.spi.EventListenerRegistry;
import org.hibernate.event.spi.*;
import org.hibernate.persister.entity.EntityPersister;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;

/** Observe Hibernate writes, including dirty checking without an explicit repository save. */
@Component
public class AuditContext implements PostInsertEventListener, PostUpdateEventListener, PostDeleteEventListener {
  private final CurrentUser user;
  private final ObjectMapper json;
  private final EntityManagerFactory factory;
  private final AuditRepository audit;

  public AuditContext(CurrentUser user, ObjectMapper json, EntityManagerFactory factory, AuditRepository audit) {
    this.user = user;
    this.json = json;
    this.factory = factory;
    this.audit = audit;
  }

  @PostConstruct
  void register() {
    var registry = factory.unwrap(SessionFactoryImplementor.class).getServiceRegistry()
        .getService(EventListenerRegistry.class);
    registry.appendListeners(EventType.POST_INSERT, this);
    registry.appendListeners(EventType.POST_UPDATE, this);
    registry.appendListeners(EventType.POST_DELETE, this);
  }

  @Override public boolean requiresPostCommitHandling(EntityPersister persister) { return false; }

  @Override public void onPostInsert(PostInsertEvent event) {
    record(event.getSession(), event.getPersister(), event.getId(), null, event.getState(), "INSERT");
  }

  @Override public void onPostUpdate(PostUpdateEvent event) {
    record(event.getSession(), event.getPersister(), event.getId(), event.getOldState(), event.getState(), "UPDATE");
  }

  @Override public void onPostDelete(PostDeleteEvent event) {
    record(event.getSession(), event.getPersister(), event.getId(), null, event.getDeletedState(), "DELETE");
  }

  private void record(EventSource session, EntityPersister entity, Object id, Object[] before, Object[] after,
                      String action) {
    String table = entity.getMappedClass().getAnnotation(Table.class).name().toUpperCase(Locale.ROOT);
    var fields = Arrays.asList(entity.getPropertyNames());
    if (!table.equals("GARAGE") && !fields.contains("garageId")) return; // shared vehicle dictionaries
    long garageId = table.equals("GARAGE") ? (Long) id : (Long) after[fields.indexOf("garageId")];
    var delta = json.createObjectNode();
    int deleted = fields.indexOf("deletedAt");
    if (before != null && deleted >= 0 && !Objects.equals(before[deleted], after[deleted])) {
      action = after[deleted] == null ? "RESTORE" : "DELETE";
      delta.set("before", json.valueToTree(before[deleted]));
      delta.set("after", json.valueToTree(after[deleted]));
    } else if (table.equals("QUOTE") && before != null) {
      int revision = fields.indexOf("revision");
      int status = fields.indexOf("status");
      if (!Objects.equals(before[revision], after[revision])) action = "PUBLISH";
      else if (before[status] != after[status]) action = after[status].toString();
      for (String field : List.of("revision", "status", "decisionActor", "decisionChannel", "decisionNote",
          "cancellationReason", "closedReason")) {
        Object value = after[fields.indexOf(field)];
        if (value != null) delta.set(field.replaceAll("([A-Z])", "_$1").toLowerCase(Locale.ROOT), json.valueToTree(value));
      }
    }
    String actor = user.staffIdentity().orElse(null);
    audit.append(session, garageId, table, (Long) id, action, actor == null ? "CUSTOMER" : "USER", actor,
        actor == null ? null : json.valueToTree(snapshot(actor)).toString(), delta.isEmpty() ? null : delta.toString());
  }

  public static Map<String,Object> snapshot(String actor) {
    return Map.of("name", actor, "schema_version", 1, "snapshot_at", Instant.now().toString());
  }
}
