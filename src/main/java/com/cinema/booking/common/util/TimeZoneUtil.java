package com.cinema.booking.common.util;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;

public final class TimeZoneUtil {

    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private TimeZoneUtil() {
    }

    public static Instant startOfDayVietnam(LocalDate date) {
        return date.atStartOfDay(VIETNAM_ZONE).toInstant();
    }

    public static Instant startOfNextDayVietnam(LocalDate date) {
        return date.plusDays(1).atStartOfDay(VIETNAM_ZONE).toInstant();
    }

    public static LocalDate toVietnamDate(Instant instant) {
        return instant.atZone(VIETNAM_ZONE).toLocalDate();
    }

    public static Instant startOfCurrentMonthVietnam(Instant now) {
        ZonedDateTime zdt = now.atZone(VIETNAM_ZONE);
        return YearMonth.from(zdt).atDay(1).atStartOfDay(VIETNAM_ZONE).toInstant();
    }

    public static Instant startOfNextMonthVietnam(Instant now) {
        ZonedDateTime zdt = now.atZone(VIETNAM_ZONE);
        return YearMonth.from(zdt).plusMonths(1).atDay(1).atStartOfDay(VIETNAM_ZONE).toInstant();
    }
}
