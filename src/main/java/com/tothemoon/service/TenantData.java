package com.tothemoon.service;

import com.tothemoon.dto.common.PageDTO;
import com.tothemoon.entity.GarageEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.springframework.http.HttpStatus.*;

@Component
public class TenantData {
  @PersistenceContext
  private EntityManager em;

  public static void require(boolean valid, String message) {
    if (!valid) throw new ResponseStatusException(BAD_REQUEST, message);
  }

  public static void conflict(boolean valid, String message) {
    if (!valid) throw new ResponseStatusException(CONFLICT, message);
  }

  public static ResponseStatusException missing() {
    return new ResponseStatusException(NOT_FOUND, "Resource not found");
  }

  public GarageEntity garage(long id, boolean lock) {
    GarageEntity g = em.find(GarageEntity.class, id, lock ? LockModeType.PESSIMISTIC_WRITE : LockModeType.NONE);
    if (g == null) throw missing();
    return g;
  }

  public <E> E find(Class<E> type, long garage, long id) {
    return list(type, garage, " and e.id=:id", Map.of("id", id), "").stream().findFirst().orElseThrow(TenantData::missing);
  }

  private <E> TypedQuery<E> select(Class<E> type, long garage, String where, Map<String, ?> p, String order) {
    TypedQuery<E> q = em.createQuery("select e from " + type.getSimpleName() + " e where e.garageId=:garage" + where + order, type);
    q.setParameter("garage", garage);
    p.forEach(q::setParameter);
    return q;
  }

  public <E> List<E> list(Class<E> type, long garage, String where, Map<String, ?> p, String order) {
    return select(type, garage, where, p, order).getResultList();
  }

  public <E> List<E> list(Class<E> type, long garage) {
    return list(type, garage, "", Map.of(), " order by e.id");
  }

  public <E, D> PageDTO<D> page(Class<E> type, long garage, String where, Map<String, ?> p, String order, int page, int size, Function<E, D> mapper) {
    require(page >= 0 && size >= 1 && size <= 100 && (long) page * size <= Integer.MAX_VALUE, "Invalid pagination");
    TypedQuery<Long> count = em.createQuery("select count(e) from " + type.getSimpleName() + " e where e.garageId=:garage" + where, Long.class);
    count.setParameter("garage", garage);
    p.forEach(count::setParameter);
    long total = count.getSingleResult();
    List<D> items = select(type, garage, where, p, order).setFirstResult(page * size).setMaxResults(size).getResultList().stream().map(mapper).toList();
    return new PageDTO<>(items, page, size, total, (int) Math.min(Integer.MAX_VALUE, (total + size - 1) / size));
  }

  public <E> E insert(E entity) {
    em.persist(entity);
    em.flush();
    return entity;
  }

  public void delete(Object e) {
    em.remove(e);
    em.flush();
  }

  public void flush() {
    em.flush();
  }

  public void refresh(Object e) {
    em.refresh(e);
  }
}
