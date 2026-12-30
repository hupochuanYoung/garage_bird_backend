package com.tothemoon.repository;

import org.hibernate.event.spi.EventSource;
import org.springframework.stereotype.Repository;

/** Use the flushing session's connection so an audit failure rolls back the business write. */
@Repository
public class AuditRepository {
  public void append(EventSource session, long garageId, String table, long id, String action,
                     String actorType, String userId, String userSnapshot, String changes) {
    session.doWork(connection -> {
      try (var statement = connection.prepareStatement("""
          insert into audit_log (garage_id, entity_type, entity_id, action, actor_type,
              user_id, user_snapshot, changes_json, created_at)
          values (?, ?, ?, ?, ?, ?, cast(? as jsonb), cast(? as jsonb), clock_timestamp())
          """)) {
        statement.setLong(1, garageId);
        statement.setString(2, table);
        statement.setLong(3, id);
        statement.setString(4, action);
        statement.setString(5, actorType);
        statement.setString(6, userId);
        statement.setString(7, userSnapshot);
        statement.setString(8, changes);
        statement.executeUpdate();
      }
    });
  }
}
