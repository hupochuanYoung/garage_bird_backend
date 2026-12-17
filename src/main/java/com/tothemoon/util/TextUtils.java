package com.tothemoon.util;

import java.util.Locale;

public final class TextUtils {

  private TextUtils() {
  }

  /**
   * Trim; blank becomes null (unknown is NULL, never an empty string).
   */
  public static String trimToNull(String value) {
    if (value == null) {
      return null;
    }
    String t = value.trim();
    return t.isEmpty() ? null : t;
  }

  /**
   * Lower-case LIKE pattern {@code %text%} for a search box; null when the text is blank.
   */
  public static String likePattern(String search) {
    return trimToNull(search) == null ? null : "%" + search.toLowerCase(Locale.ROOT) + "%";
  }

  /**
   * Registration normalisation: ASCII upper-case, spaces and hyphens removed. Null when blank.
   */
  public static String normalizeReg(String reg) {
    String t = trimToNull(reg);
    if (t == null) {
      return null;
    }
    String n = t.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    return n.isEmpty() ? null : n;
  }

  /**
   * Mask all but the last three characters, e.g. +353850000001 -> *********001.
   */
  public static String mask(String value) {
    if (value == null || value.isEmpty()) {
      return null;
    }
    int keep = Math.min(3, value.length());
    return "*".repeat(value.length() - keep) + value.substring(value.length() - keep);
  }
}
