package com.boilerplate.app.middleware;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a controller endpoint as idempotent using the {@code Idempotency-Key} HTTP header.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotent {

    /**
     * Whether the Idempotency-Key header is strictly required.
     * If false, requests without the header execute normally without idempotency caching.
     */
    boolean required() default false;

    /**
     * Time-to-live for cached idempotency responses in seconds.
     */
    long ttlSeconds() default 86400;
}
