// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack;

import org.junit.Test;

import ca.kava.it.sentryrack.model.LogEntry;
import ca.kava.it.sentryrack.model.RackStatus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * JUnit tests for LogEntry.
 * Checks which entries belong on the Alerts screen and which on the Activity screen.
 */
public class LogEntryUnitTest {

    private LogEntry alert(LogEntry.Status status, long timestamp, long resolvedAt) {
        return new LogEntry("l1", LogEntry.Type.ALERT, "rack-1", "Rack 1", "loc-1", timestamp, null,
                RackStatus.Issue.LEAK, RackStatus.Condition.CRITICAL, status, resolvedAt,
                status == LogEntry.Status.RESOLVED ? "user-1" : null);
    }

    private LogEntry rackLog(LogEntry.Type type, long timestamp) {
        return new LogEntry("l2", type, "rack-1", "Rack 1", "loc-1", timestamp, "user-1",
                null, null, null, 0, null);
    }

    // 1. An active alert is shown on the Alerts screen, not on Activity
    @Test
    public void activeAlert_isOnTheAlertsScreenOnly() {
        LogEntry entry = alert(LogEntry.Status.ACTIVE, 1000, 0);

        assertTrue(entry.isActiveAlert());
        assertFalse(entry.showsInActivity());
    }

    // 2. A resolved alert leaves the Alerts screen and appears on Activity
    @Test
    public void resolvedAlert_isOnTheActivityScreenOnly() {
        LogEntry entry = alert(LogEntry.Status.RESOLVED, 1000, 5000);

        assertFalse(entry.isActiveAlert());
        assertTrue(entry.showsInActivity());
    }

    // 3. Rack created and rack deleted appear on Activity, never as alerts
    @Test
    public void rackLogs_areOnTheActivityScreen() {
        LogEntry created = rackLog(LogEntry.Type.RACK_CREATED, 1000);
        LogEntry deleted = rackLog(LogEntry.Type.RACK_DELETED, 2000);

        assertTrue(created.showsInActivity());
        assertTrue(deleted.showsInActivity());
        assertFalse(created.isActiveAlert());
        assertFalse(deleted.isActiveAlert());
    }

    // 4. A resolved alert is placed in Activity at the time it was resolved
    @Test
    public void activityTime_resolvedAlert_usesResolveTime() {
        assertEquals(5000, alert(LogEntry.Status.RESOLVED, 1000, 5000).activityTime());
    }

    // 5. Rack logs and active alerts use their own time
    @Test
    public void activityTime_otherEntries_useTheirTimestamp() {
        assertEquals(1000, rackLog(LogEntry.Type.RACK_CREATED, 1000).activityTime());
        assertEquals(1000, alert(LogEntry.Status.ACTIVE, 1000, 0).activityTime());
    }

    // 6. A resolved alert without a resolve time falls back to its timestamp
    @Test
    public void activityTime_resolvedWithoutResolveTime_usesTimestamp() {
        assertEquals(1000, alert(LogEntry.Status.RESOLVED, 1000, 0).activityTime());
    }
}
