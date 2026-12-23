package com.JomeTech.jometech.util;

import com.walter.toolkit.security_starter.exception.ApiException;
import org.springframework.http.HttpStatus;

import java.time.Duration;
import java.time.Instant;

public final class PayoutGuards {
    private PayoutGuards() {}

    public static void requireMinimumWait(Instant startedAt, long minMinutes) {
        if (startedAt == null || minMinutes <= 0) return;
        Instant earliest = startedAt.plus(Duration.ofMinutes(minMinutes));
        if (Instant.now().isBefore(earliest)) {
            long left = Math.max(1, Duration.between(Instant.now(), earliest).toMinutes());
            throw new ApiException(HttpStatus.CONFLICT, "TOO_EARLY_TO_MARK_FAILED",
                    "This payout was sent less than " + minMinutes + " minutes ago and M-Pesa may still send a result. Try again in about " + left + " minute(s).");
        }
    }
}
