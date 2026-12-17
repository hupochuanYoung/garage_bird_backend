package com.tothemoon.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.HashMap;
import java.util.Map;

/**
 * Bounded, per-instance limiter. Multi-instance deployment must also configure an edge limiter.
 */
@Component
public class PortalRateLimit implements HandlerInterceptor {
  private final Map<String, Window> windows = new HashMap<>();

  @Override
  public synchronized boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
    long minute = System.currentTimeMillis() / 60000;
    windows.entrySet().removeIf(x -> x.getValue().minute() != minute);
    String key = request.getRemoteAddr();
    Window w = windows.get(key);
    if (w == null && windows.size() >= 10000)
      throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Try again later");
    int count = w == null ? 1 : w.count() + 1;
    if (count > 60) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Try again later");
    windows.put(key, new Window(minute, count));
    return true;
  }

  private record Window(long minute, int count) {
  }
}
