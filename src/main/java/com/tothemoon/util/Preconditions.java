package com.tothemoon.util;

import com.tothemoon.dto.common.PageDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.function.Function;
import com.tothemoon.service.BusinessConflict;

import static org.springframework.http.HttpStatus.*;

/**
 * Request validation helpers that answer with the matching HTTP status.
 */
public final class Preconditions {
  private Preconditions() {
  }

  public static void require(boolean valid, String message) {
    if (!valid) throw new ResponseStatusException(BAD_REQUEST, message);
  }

  public static void conflict(boolean valid, String message) {
    if (!valid) throw new ResponseStatusException(CONFLICT, message);
  }

  public static ResponseStatusException missing() {
    return new ResponseStatusException(NOT_FOUND, "Resource not found");
  }

  public static void validateDeletionIds(List<Long> ids) {
    require(ids != null && !ids.isEmpty() && ids.size() <= 100
        && ids.stream().allMatch(id -> id != null && id > 0)
        && new HashSet<>(ids).size() == ids.size(), "Expected 1–100 distinct positive ids");
  }

  public static void validateDeletionTargets(List<Long> ids, List<?> locked) {
    // The tenant-scoped query only returns unique, visible rows from the requested IDs.
    if (locked.size() != ids.size()) throw missing();
  }

  public static void validateDeletionConflicts(Map<Long, String> reasons) {
    if (reasons.isEmpty()) return;
    var conflicts = reasons.entrySet().stream().sorted(Map.Entry.comparingByKey())
        .map(e -> Map.of("id", e.getKey(), "reason", e.getValue())).toList();
    throw new BusinessConflict("DELETE_CONFLICT", "Records have business history").with("conflicts", conflicts);
  }

  public static Pageable pageable(int page, int size) {
    require(page >= 0 && size >= 1 && size <= 100 && (long) page * size <= Integer.MAX_VALUE, "Invalid pagination");
    return PageRequest.of(page, size);
  }

  public static <E, D> PageDTO<D> toPage(Page<E> rows, Function<E, D> mapper) {
    int size = rows.getSize();
    long total = rows.getTotalElements();
    return new PageDTO<>(rows.getContent().stream().map(mapper).toList(), rows.getNumber(), size, total, (int) Math.min(Integer.MAX_VALUE, (total + size - 1) / size));
  }
}
