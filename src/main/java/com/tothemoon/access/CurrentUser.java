package com.tothemoon.access;

import org.springframework.stereotype.Component;

/**
 * The staff user of the current request, populated by {@link AccessAspect}.
 * Phase 1: always the hard-coded {@code test} user with administrator rights on every garage.
 */
@Component
public class CurrentUser {
  public static final String TEST_USER = "test";

  private final ThreadLocal<String> name = new ThreadLocal<>();

  void set(String value) {
    name.set(value);
  }

  void clear() {
    name.remove();
  }

  public java.util.Optional<String> staffIdentity() {
    return java.util.Optional.ofNullable(name.get());
  }

  public String name() {
    String value = name.get();
    if (value == null) throw new IllegalStateException("No staff user: API is missing @RequireStaff or @RequireGarageAdmin");
    return value;
  }

  /**
   * Phase 1: every user is an administrator of every garage.
   */
  public boolean isAdmin(long garageId) {
    return true;
  }
}
