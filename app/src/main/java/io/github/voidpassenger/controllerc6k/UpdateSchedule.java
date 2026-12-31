package io.github.voidpassenger.controllerc6k;

import java.util.concurrent.TimeUnit;

/** Request freshness and reminder frequency are independent of each other. */
final class UpdateSchedule {
    static final long REOPEN = TimeUnit.MINUTES.toMillis(2);
    static final long ACTIVE = TimeUnit.MINUTES.toMillis(10);
    static final long REMINDER = TimeUnit.MINUTES.toMillis(30);

    private UpdateSchedule() {}

    static long untilCheck(long now, long checkedAt, boolean entering) {
        long elapsed = now - checkedAt;
        if (checkedAt <= 0 || elapsed < 0 || elapsed >= (entering ? REOPEN : ACTIVE)) return 0;
        return ACTIVE - elapsed;
    }

    static long failureDelay(int failures) {
        return Math.min(ACTIVE, TimeUnit.MINUTES.toMillis(1L << Math.min(4, Math.max(0, failures - 1))));
    }

    static boolean show(String version, String shown, long shownAt, long now) {
        return !version.equals(shown) || shownAt <= 0 || now < shownAt || now - shownAt >= REMINDER;
    }
}
