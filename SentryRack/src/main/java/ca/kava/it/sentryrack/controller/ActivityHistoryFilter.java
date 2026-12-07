// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack.controller;

import java.util.ArrayList;
import java.util.List;

import ca.kava.it.sentryrack.model.LogEntry;

/**
 * Activity screen: which entries to show for the time chips (7 days / 30 days / All time)
 * and the user's "Clear my activity". Plain Java, easy to unit test.
 * Clearing never deletes anything: entries up to the cleared time are only hidden for this user.
 * @author Krushna Patel
 * @date 2026-12-07
 */
public final class ActivityHistoryFilter {

    public static final long DAY_MS = 24L * 60 * 60 * 1000;

    private ActivityHistoryFilter() {
        // Only static helpers
    }

    /** The time chips, in the same order as on the screen. */
    public enum TimeRange {
        LAST_7_DAYS(7), LAST_30_DAYS(30), ALL_TIME(0);

        public final int days;

        TimeRange(int days) {
            this.days = days;
        }

        /** "Show older activity": 7 days -> 30 days -> All time. */
        public TimeRange older() {
            return this == LAST_7_DAYS ? LAST_30_DAYS : ALL_TIME;
        }

        /** Oldest time shown, or 0 for All time. */
        public long startTime(long now) {
            return days == 0 ? 0 : now - days * DAY_MS;
        }
    }

    /**
     * Keeps the entries newer than the chosen range and newer than the user's cleared time.
     * @param entries     the Activity list, already filtered by type (LogController.activity)
     * @param clearedAt   users/{uid}/activityClearedAt, 0 when the user never cleared
     * @param showCleared true after "Show cleared events": the cleared time is ignored
     */
    public static List<LogEntry> apply(List<LogEntry> entries, TimeRange range, long clearedAt,
                                       boolean showCleared, long now) {
        long start = Math.max(range.startTime(now), showCleared ? 0 : clearedAt);
        List<LogEntry> result = new ArrayList<>();
        for (LogEntry entry : entries) {
            if (start == 0 || entry.activityTime() > start) result.add(entry);
        }
        return result;
    }

    /** True when an empty list is empty because the user cleared it ("You're all caught up"). */
    public static boolean emptyBecauseCleared(int shownCount, long clearedAt, boolean showCleared) {
        return shownCount == 0 && clearedAt > 0 && !showCleared;
    }
}
