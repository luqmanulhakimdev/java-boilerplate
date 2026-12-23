package com.boilerplate.app.common.helper;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

public final class DateTimeHelper {

    private static final DateTimeFormatter ISO_UTC_FORMATTER = DateTimeFormatter.ISO_INSTANT;

    private DateTimeHelper() {}

    public static Instant nowUtc() {
        return Instant.now();
    }

    public static String formatIsoUtc(Instant instant) {
        return instant == null ? null : ISO_UTC_FORMATTER.format(instant);
    }

    public static ZonedDateTime toUtc(Instant instant) {
        return instant == null ? null : instant.atZone(ZoneOffset.UTC);
    }

    public static boolean isExpired(Instant expiresAt) {
        return expiresAt == null || expiresAt.isBefore(Instant.now());
    }
}
