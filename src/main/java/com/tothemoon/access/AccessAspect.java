package com.tothemoon.access;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

/**
 * Single place for staff API access control.
 * Phase 1 allows every call and binds the hard-coded test user; real authentication and
 * garage role checks belong in {@link #authorize(long, boolean)}.
 */
@Aspect
@Component
public class AccessAspect {
  private final CurrentUser currentUser;

  private final com.tothemoon.repository.GarageRepository garages;

  public AccessAspect(CurrentUser currentUser, com.tothemoon.repository.GarageRepository garages) {
    this.garages = garages;
    this.currentUser = currentUser;
  }

  @Around("@annotation(com.tothemoon.access.RequireStaff)")
  public Object staff(ProceedingJoinPoint call) throws Throwable {
    return proceed(call, false);
  }

  @Around("@annotation(com.tothemoon.access.RequireGarageAdmin)")
  public Object admin(ProceedingJoinPoint call) throws Throwable {
    return proceed(call, true);
  }

  private Object proceed(ProceedingJoinPoint call, boolean admin) throws Throwable {
    long garageId = garageId(call);
    authorize(garageId, admin);
    garages.getOrThrow(garageId);
    currentUser.set(CurrentUser.TEST_USER);
    try {
      return call.proceed();
    } finally {
      currentUser.clear();
    }
  }

  /**
   * Phase 1: allow everything.
   */
  private void authorize(long garageId, boolean admin) {
  }

  private long garageId(ProceedingJoinPoint call) {
    String[] names = ((MethodSignature) call.getSignature()).getParameterNames();
    Object[] args = call.getArgs();
    for (int i = 0; i < names.length; i++)
      if ("garageId".equals(names[i]) && args[i] instanceof Long id) return id;
    throw new IllegalStateException("Access-controlled API needs a long garageId parameter");
  }
}
