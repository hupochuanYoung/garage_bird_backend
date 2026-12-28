package com.tothemoon.service;

import com.tothemoon.access.CurrentUser;
import com.tothemoon.entity.GarageEntity;
import com.tothemoon.repository.GarageRepository;
import junit.framework.TestCase;
import org.springframework.jdbc.core.JdbcTemplate;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SoftDeleteServiceTest extends TestCase {
  private final List<Long> locked = new ArrayList<>();
  private final List<Long> writes = new ArrayList<>();

  private SoftDeleteService service() {
    var garages = (GarageRepository) Proxy.newProxyInstance(getClass().getClassLoader(),
        new Class<?>[]{GarageRepository.class}, (proxy, method, args) -> {
          assertEquals("lockOrThrow", method.getName());
          assertEquals(7L, args[0]);
          return new GarageEntity();
        });
    var jdbc = new JdbcTemplate() {
      @Override public List<Map<String,Object>> queryForList(String sql, Object... args) {
        assertTrue(sql.contains("garage_id=?") && sql.contains("deleted_at is null") && sql.endsWith("for update"));
        assertEquals(7L, args[0]);
        long id = (Long) args[1];
        locked.add(id);
        return List.of(Map.of("status", id == 3 ? "PUBLISHED" : "DRAFT", "id", id));
      }

      @Override public <T> T queryForObject(String sql, Class<T> type, Object... args) {
        return type.cast(false);
      }

      @Override public int update(String sql, Object... args) {
        assertTrue(sql.startsWith("update quote set deleted_at=current_timestamp where garage_id=?"));
        assertEquals(7L, args[0]);
        writes.add((Long) args[1]);
        return 1;
      }
    };
    return new SoftDeleteService(garages, jdbc, new CurrentUser());
  }

  public void testBatchChecksAllRowsBeforeWriting() {
    try {
      service().delete(7, SoftDeleteService.Target.QUOTE, List.of(3L, 1L));
      fail("A published quote must block the whole batch");
    } catch (BusinessConflict ex) {
      assertEquals("DELETE_CONFLICT", ex.getBody().getProperties().get("code"));
      assertEquals(List.of(1L, 3L), locked);
      assertTrue(writes.isEmpty());
    }
  }

  public void testDraftDeletionOnlyWritesParentTimestamp() {
    service().delete(7, SoftDeleteService.Target.QUOTE, List.of(2L, 1L));
    assertEquals(List.of(1L, 2L), writes);
  }
}
