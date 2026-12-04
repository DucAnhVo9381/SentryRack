// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.controller;

import org.junit.Test;

import ca.kava.it.sentryrack.model.RackStatus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class RackStatusUnitTest {

    private static final long STALE = RackStatus.STALE_AFTER_MS;

    // Healthy reading: tank 50 %, 4 A, AQI 1, TVOC 20, door closed, no leak
    private RackStatus reading(boolean leak, double coolant, double amps,
                               boolean doorOpen, int aqi, int tvoc) {
        return new RackStatus("rack-1", "Rack 1", System.currentTimeMillis(),
                false, true, coolant, leak, amps, 0, doorOpen, aqi, tvoc, 0);
    }

    private RackStatus healthy() {
        return reading(false, 50, 4, false, 1, 20);
    }

    @Test
    public void placeholderIsOfflineWithZeroHealth() {
        RackStatus rack = RackStatus.placeholder("rack-1", "Rack 1");

        assertEquals(RackStatus.Condition.WARNING, rack.getCondition(STALE));
        assertEquals(0, rack.getHealthScore(STALE));
        assertFalse(rack.hasSensorData);
        assertTrue(rack.getIssues(STALE).contains(RackStatus.Issue.OFFLINE));
    }

    @Test
    public void leakIsCriticalEvenWhenReadingsAreStale() {
        RackStatus rack = new RackStatus("rack-1", "Rack 1", 0,
                false, true, 50, true, 4, 0, false, 1, 20, 0);

        assertEquals(RackStatus.Condition.CRITICAL, rack.getCondition(STALE));
    }

    @Test
    public void normalReadingsAreHealthyWithFullScore() {
        RackStatus rack = healthy();

        assertEquals(RackStatus.Condition.HEALTHY, rack.getCondition(STALE));
        assertEquals(100, rack.getHealthScore(STALE));
        assertTrue(rack.getIssues(STALE).isEmpty());
    }

    @Test
    public void readingsOlderThanThresholdAreOffline() {
        RackStatus rack = new RackStatus("rack-1", "Rack 1",
                System.currentTimeMillis() - STALE - 1,
                false, true, 50, false, 4, 0, false, 1, 20, 0);

        assertTrue(rack.isStale(STALE));
        assertEquals(RackStatus.Condition.WARNING, rack.getCondition(STALE));
        assertEquals(0, rack.getHealthScore(STALE));
    }

    @Test
    public void leakIsCriticalAndRemovesFiftyPoints() {
        RackStatus rack = reading(true, 50, 4, false, 1, 20);

        assertEquals(RackStatus.Condition.CRITICAL, rack.getCondition(STALE));
        assertEquals(50, rack.getHealthScore(STALE));
    }

    @Test
    public void coolantOverflowIsCriticalAndLowCoolantIsWarning() {
        RackStatus overflow = reading(false, 90, 4, false, 1, 20);
        RackStatus low = reading(false, 15, 4, false, 1, 20);

        assertEquals(RackStatus.Condition.CRITICAL, overflow.getCondition(STALE));
        assertEquals(70, overflow.getHealthScore(STALE));
        assertEquals(RackStatus.Condition.WARNING, low.getCondition(STALE));
        assertEquals(80, low.getHealthScore(STALE));
    }

    @Test
    public void overCurrentIsCriticalAndHighCurrentIsWarning() {
        RackStatus over = reading(false, 50, 10, false, 1, 20);
        RackStatus high = reading(false, 50, 8, false, 1, 20);

        assertEquals(RackStatus.Condition.CRITICAL, over.getCondition(STALE));
        assertEquals(70, over.getHealthScore(STALE));
        assertEquals(RackStatus.Condition.WARNING, high.getCondition(STALE));
        assertEquals(90, high.getHealthScore(STALE));
    }

    @Test
    public void poorAirIsCriticalByAqiOrTvoc() {
        RackStatus byAqi = reading(false, 50, 4, false, 4, 20);
        RackStatus byTvoc = reading(false, 50, 4, false, 1, 400);

        assertEquals(RackStatus.Condition.CRITICAL, byAqi.getCondition(STALE));
        assertEquals(RackStatus.Condition.CRITICAL, byTvoc.getCondition(STALE));
        assertEquals(70, byAqi.getHealthScore(STALE));
    }

    @Test
    public void decliningAirIsWarning() {
        RackStatus rack = reading(false, 50, 4, false, 3, 20);

        assertEquals(RackStatus.Condition.WARNING, rack.getCondition(STALE));
        assertEquals(90, rack.getHealthScore(STALE));
    }

    @Test
    public void openDoorLowersScoreButRackStaysHealthy() {
        RackStatus rack = reading(false, 50, 4, true, 1, 20);

        assertEquals(RackStatus.Condition.HEALTHY, rack.getCondition(STALE));
        assertEquals(90, rack.getHealthScore(STALE));
        assertTrue(rack.getIssues(STALE).contains(RackStatus.Issue.DOOR_OPEN));
    }

    @Test
    public void severalProblemsAddUpAndScoreNeverGoesBelowZero() {
        RackStatus rack = reading(true, 95, 11, true, 5, 500);

        assertEquals(RackStatus.Condition.CRITICAL, rack.getCondition(STALE));
        assertEquals(0, rack.getHealthScore(STALE));
    }

    @Test
    public void mostSevereIssueIsListedFirst() {
        RackStatus rack = reading(false, 15, 4, true, 4, 20);

        assertEquals(RackStatus.Issue.POOR_AIR, rack.getIssues(STALE).get(0));
        assertEquals(3, rack.getIssues(STALE).size());
    }

    @Test
    public void equalityAndHashCodeReflectRackFields() {
        long timestamp = System.currentTimeMillis();
        RackStatus first = new RackStatus("rack-1", "Rack 1", timestamp,
                false, true, 50, false, 4, 0, false, 1, 20, 0);
        RackStatus same = new RackStatus("rack-1", "Rack 1", timestamp,
                false, true, 50, false, 4, 0, false, 1, 20, 0);
        RackStatus different = new RackStatus("rack-1", "Rack 2", timestamp,
                false, true, 50, false, 4, 0, false, 1, 20, 0);

        assertEquals(first, same);
        assertEquals(first.hashCode(), same.hashCode());
        assertNotEquals(first, different);
        assertFalse(first.equals(null));
    }
}
