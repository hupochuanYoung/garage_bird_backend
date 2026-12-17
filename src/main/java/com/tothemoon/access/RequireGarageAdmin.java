package com.tothemoon.access;

import java.lang.annotation.*;

/**
 * Marks a staff API that requires administrator access to the garage identified by the {@code garageId} path variable.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireGarageAdmin {
}
