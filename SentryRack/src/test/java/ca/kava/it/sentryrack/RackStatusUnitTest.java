// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import ca.kava.it.sentryrack.model.RackStatus;
import ca.kava.it.sentryrack.model.RackStatus.Condition;
import ca.kava.it.sentryrack.model.RackStatus.HealthReport;
import ca.kava.it.sentryrack.model.RackStatus.Issue;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * JUnit tests for RackStatus.
 * The condition, score and issues come from the report written by rackMonitor.py.
 * The app decides only OFFLINE (readings older than STALE_AFTER_MS).
 */
public class RackStatusUnitTest {

    private static final long STALE = RackStatus.STALE_AFTER_MS;

    private RackStatus rack(long timestamp, HealthReport report) {
        return new RackStatus("rack-1", "Rack 1", "Floor 1", "Room A", timestamp, true,
                50, 4, 480, false, 1, 20, 450, report);
    }

    private RackStatus fresh(HealthReport report) {
        return rack(System.currentTimeMillis(), report);
    }

    private RackStatus old(HealthReport report) {
        return rack(System.currentTimeMillis() - STALE - 1000, report);
    }

    private HealthReport report(Condition condition, int score, Issue... issues) {
        return new HealthReport(condition, score, Arrays.asList(issues));
    }

    // 1. A rack that never sent readings is offline with a score of 0
    @Test
    public void placeholder_isOfflineWithZeroHealth() {
        RackStatus rack = RackStatus.placeholder("rack-1", "Rack 1");

        assertEquals(Condition.WARNING, rack.getCondition(STALE));
        assertEquals(0, rack.getHealthScore(STALE));
        assertFalse(rack.hasSensorData);
        assertEquals(Collections.singletonList(Issue.OFFLINE), rack.getIssues(STALE));
    }

    // 2. Fresh readings show the condition, score and issues from the report
    @Test
    public void freshRack_usesTheReportOfTheScript() {
        RackStatus rack = fresh(report(Condition.CRITICAL, 50, Issue.LEAK));

        assertEquals(Condition.CRITICAL, rack.getCondition(STALE));
        assertEquals(50, rack.getHealthScore(STALE));
        assertEquals(Collections.singletonList(Issue.LEAK), rack.getIssues(STALE));
    }

    // 3. A healthy report gives a healthy rack with a full score
    @Test
    public void freshRack_healthyReport_isHealthy() {
        RackStatus rack = fresh(report(Condition.HEALTHY, 100));

        assertEquals(Condition.HEALTHY, rack.getCondition(STALE));
        assertEquals(100, rack.getHealthScore(STALE));
        assertTrue(rack.getIssues(STALE).isEmpty());
    }

    // 4. A warning report keeps its lower score and its issue
    @Test
    public void freshRack_warningReport_isWarning() {
        RackStatus rack = fresh(report(Condition.WARNING, 80, Issue.COOLANT_LOW));

        assertEquals(Condition.WARNING, rack.getCondition(STALE));
        assertEquals(80, rack.getHealthScore(STALE));
    }

    // 5. Fresh readings without a report are not treated as a problem
    @Test
    public void freshRack_withoutReport_isHealthy() {
        RackStatus rack = fresh(null);

        assertEquals(Condition.HEALTHY, rack.getCondition(STALE));
        assertEquals(100, rack.getHealthScore(STALE));
        assertTrue(rack.getIssues(STALE).isEmpty());
    }

    // 6. Old readings make the rack offline, whatever the report said
    @Test
    public void oldReadings_makeTheRackOffline() {
        RackStatus rack = old(report(Condition.HEALTHY, 100));

        assertTrue(rack.isStale(STALE));
        assertEquals(Condition.WARNING, rack.getCondition(STALE));
        assertEquals(0, rack.getHealthScore(STALE));
        assertEquals(Collections.singletonList(Issue.OFFLINE), rack.getIssues(STALE));
    }

    // 7. An offline rack hides the old issues, because they cannot be trusted any more
    @Test
    public void oldReadings_hideTheOtherIssues() {
        RackStatus rack = old(report(Condition.WARNING, 80, Issue.COOLANT_LOW));

        assertEquals(Collections.singletonList(Issue.OFFLINE), rack.getIssues(STALE));
    }

    // 8. An offline rack still shows a leak as critical
    @Test
    public void oldReadings_leakStaysCritical() {
        RackStatus rack = old(report(Condition.CRITICAL, 50, Issue.LEAK, Issue.COOLANT_LOW));

        assertEquals(Condition.CRITICAL, rack.getCondition(STALE));
        assertEquals(Arrays.asList(Issue.LEAK, Issue.OFFLINE), rack.getIssues(STALE));
    }

    // 9. The readings are fresh until they are older than the limit
    @Test
    public void isStale_dependsOnTheAgeOfTheReadings() {
        long now = System.currentTimeMillis();

        assertFalse(rack(now, null).isStale(STALE));
        assertFalse(rack(now - STALE + 5000, null).isStale(STALE));
        assertTrue(rack(now - STALE - 1000, null).isStale(STALE));
        assertTrue(rack(0, null).isStale(STALE));
    }

    // 10. The score is kept between 0 and 100
    @Test
    public void healthReport_scoreIsKeptBetween0And100() {
        assertEquals(100, report(Condition.HEALTHY, 250).healthScore);
        assertEquals(0, report(Condition.CRITICAL, -30).healthScore);
        assertEquals(70, report(Condition.CRITICAL, 70).healthScore);
    }

    // 11. withDetails changes only the name, floor and room
    @Test
    public void withDetails_keepsReadingsAndReport() {
        RackStatus original = fresh(report(Condition.CRITICAL, 50, Issue.LEAK));
        RackStatus renamed = original.withDetails("Rack 2", "Floor 3", "Room C");

        assertEquals("Rack 2", renamed.name);
        assertEquals("Floor 3", renamed.floorName);
        assertEquals("Room C", renamed.roomName);
        assertEquals(original.rackId, renamed.rackId);
        assertEquals(original.timestamp, renamed.timestamp);
        assertEquals(original.coolantLevel, renamed.coolantLevel, 0.0);
        assertEquals(original.report, renamed.report);
    }

    // 12. Equal racks are equal, and a different report or name makes them different
    @Test
    public void equalsAndHashCode_includeNameAndReport() {
        long timestamp = System.currentTimeMillis();
        RackStatus first = rack(timestamp, report(Condition.WARNING, 80, Issue.COOLANT_LOW));
        RackStatus same = rack(timestamp, report(Condition.WARNING, 80, Issue.COOLANT_LOW));
        RackStatus otherReport = rack(timestamp, report(Condition.CRITICAL, 50, Issue.LEAK));

        assertEquals(first, same);
        assertEquals(first.hashCode(), same.hashCode());
        assertNotEquals(first, otherReport);
        assertNotEquals(first, first.withDetails("Other", "Floor 1", "Room A"));
        assertNotEquals(first, first.withDetails("Rack 1", "Floor 2", "Room A"));
        assertFalse(first.equals(null));
    }
}
