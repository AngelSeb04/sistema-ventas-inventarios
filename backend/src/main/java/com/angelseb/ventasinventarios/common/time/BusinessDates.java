package com.angelseb.ventasinventarios.common.time;

import com.angelseb.ventasinventarios.common.error.ApiException;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public final class BusinessDates {

    public static final String ZONE_ID = "America/Lima";
    public static final ZoneId ZONE = ZoneId.of(ZONE_ID);

    private BusinessDates() {
    }

    public static Instant startOfDay(LocalDate date) {
        return date.atStartOfDay(ZONE).toInstant();
    }

    public static Range inclusiveRange(LocalDate from, LocalDate to) {
        if (outsideSupportedYears(from) || outsideSupportedYears(to)
                || (from != null && to != null && from.isAfter(to))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "El intervalo de fechas no es válido.");
        }
        return new Range(from == null ? null : startOfDay(from), to == null ? null : startOfDay(to.plusDays(1)));
    }

    private static boolean outsideSupportedYears(LocalDate date) {
        return date != null && (date.getYear() < 1 || date.getYear() > 9999);
    }

    public record Range(Instant start, Instant endExclusive) {
    }
}
