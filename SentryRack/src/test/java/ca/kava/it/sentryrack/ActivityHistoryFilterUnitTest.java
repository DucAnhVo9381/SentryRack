// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import ca.kava.it.sentryrack.controller.ActivityHistoryFilter;
import ca.kava.it.sentryrack.controller.ActivityHistoryFilter.TimeRange;
import ca.kava.it.sentryrack.model.LogEntry;
import ca.kava.it.sentryrack.model.RackStatus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * JUnit tests for ActivityHistoryFilter: the time range chips and "Clear my activity".
 * @author Krushna Patel
 * @date 2026-12-07
 */
public class ActivityHistoryFilterUnitTest {

    private static final long DAY = ActivityHistoryFilter.DAY_MS;
    private static final long NOW = 100 * DAY;

    private LogEntry rackLog(String id, long timestamp) {
        return new LogEntry(id, LogEntry.Type.RACK_CREATED, "rack-1", "Rack 1", "loc-1", timestamp,
                "user-1", null, null, null, 0, null);
    }

    private LogEntry resolvedAlert(String id, long timestamp, long resolvedAt) {
        return new LogEntry(id, LogEntry.Type.ALERT, "rack-1", "Rack 1", "loc-1", timestamp, null,
                RackStatus.Issue.LEAK, RackStatus.Condition.CRITICAL, LogEntry.Status.RESOLVED,
                resolvedAt, "user-1");
    }

    private final List<LogEntry> entries = Arrays.asList(
            rackLog("today", NOW - DAY / 2),
            rackLog("lastWeek", NOW - 6 * DAY),
            rackLog("lastMonth", NOW - 20 * DAY),
            rackLog("old", NOW - 60 * DAY));

    // 1. The default 7 days hides older entries
    @Test
    public void sevenDays_keepsOnlyTheLastWeek() {
        List<LogEntry> shown = ActivityHistoryFilter.apply(entries, TimeRange.LAST_7_DAYS, 0, false, NOW);

        assertEquals(2, shown.size());
        assertEquals("today", shown.get(0).id);
        assertEquals("lastWeek", shown.get(1).id);
    }

    // 2. 30 days and All time show more
    @Test
    public void widerRanges_showMore() {
        assertEquals(3, ActivityHistoryFilter.apply(entries, TimeRange.LAST_30_DAYS, 0, false, NOW).size());
        assertEquals(4, ActivityHistoryFilter.apply(entries, TimeRange.ALL_TIME, 0, false, NOW).size());
    }

    // 3. "Show older activity" goes 7 days -> 30 days -> All time and stays there
    @Test
    public void older_stepsThroughTheRanges() {
        assertEquals(TimeRange.LAST_30_DAYS, TimeRange.LAST_7_DAYS.older());
        assertEquals(TimeRange.ALL_TIME, TimeRange.LAST_30_DAYS.older());
        assertEquals(TimeRange.ALL_TIME, TimeRange.ALL_TIME.older());
    }

    // 4. Clear hides everything up to the cleared time, even with All time
    @Test
    public void clear_hidesEntriesUpToTheClearedTime() {
        long clearedAt = NOW - DAY;
        List<LogEntry> shown = ActivityHistoryFilter.apply(entries, TimeRange.ALL_TIME, clearedAt, false, NOW);

        assertEquals(1, shown.size());
        assertEquals("today", shown.get(0).id);
    }

    // 5. "Show cleared events" ignores the cleared time again
    @Test
    public void showCleared_ignoresTheClearedTime() {
        List<LogEntry> shown = ActivityHistoryFilter.apply(entries, TimeRange.ALL_TIME, NOW, true, NOW);

        assertEquals(4, shown.size());
    }

    // 6. A resolved alert uses its resolve time, not the time it was raised
    @Test
    public void resolvedAlert_usesTheResolveTime() {
        LogEntry alert = resolvedAlert("alert", NOW - 40 * DAY, NOW - DAY);
        List<LogEntry> shown = ActivityHistoryFilter.apply(Arrays.asList(alert),
                TimeRange.LAST_7_DAYS, 0, false, NOW);

        assertEquals(1, shown.size());
    }

    // 7. The "You're all caught up" state only shows when the list is empty because of Clear
    @Test
    public void emptyBecauseCleared_onlyAfterAClear() {
        assertTrue(ActivityHistoryFilter.emptyBecauseCleared(0, NOW, false));
        assertFalse(ActivityHistoryFilter.emptyBecauseCleared(0, 0, false));      // never cleared
        assertFalse(ActivityHistoryFilter.emptyBecauseCleared(2, NOW, false));    // new events
        assertFalse(ActivityHistoryFilter.emptyBecauseCleared(0, NOW, true));     // showing cleared
    }
}
