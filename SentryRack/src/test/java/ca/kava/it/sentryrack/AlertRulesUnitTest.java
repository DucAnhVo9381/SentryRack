// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import ca.kava.it.sentryrack.model.Alert;
import ca.kava.it.sentryrack.model.AlertRules;
import ca.kava.it.sentryrack.model.RackStatus.Issue;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * JUnit tests for AlertRules.
 * Checks when a rack problem becomes a new alert: active alerts, cooldown and info-only issues.
 */
public class AlertRulesUnitTest {

    private static final long NOW = 10_000_000L;
    private static final long COOLDOWN = AlertRules.COOLDOWN_MS;

    private Alert active(Issue issue) {
        return new Alert("a1", "rack-1", "Rack 1", issue, Alert.Status.ACTIVE, NOW - 1000, 0, null);
    }

    private Alert resolvedAt(Issue issue, long resolvedAt) {
        return new Alert("a2", "rack-1", "Rack 1", issue, Alert.Status.RESOLVED,
                resolvedAt - 1000, resolvedAt, "user-1");
    }

    private List<Issue> raise(List<Issue> issues, Alert... existing) {
        return AlertRules.issuesToRaise(issues, new ArrayList<>(Arrays.asList(existing)), NOW);
    }

    // 1. A new problem with no history gets an alert
    @Test
    public void issuesToRaise_newIssueWithNoHistory_isRaised() {
        assertEquals(Collections.singletonList(Issue.LEAK),
                raise(Collections.singletonList(Issue.LEAK)));
    }

    // 2. A problem that already has an active alert is not raised again
    @Test
    public void issuesToRaise_activeAlertExists_isNotRaisedAgain() {
        assertTrue(raise(Collections.singletonList(Issue.LEAK), active(Issue.LEAK)).isEmpty());
    }

    // 3. Right after an alert is resolved, the same problem waits for the cooldown
    @Test
    public void issuesToRaise_justResolved_waitsForCooldown() {
        assertTrue(raise(Collections.singletonList(Issue.LEAK),
                resolvedAt(Issue.LEAK, NOW - 60_000)).isEmpty());
    }

    // 4. After the cooldown the problem alerts again
    @Test
    public void issuesToRaise_cooldownOver_isRaisedAgain() {
        assertEquals(Collections.singletonList(Issue.LEAK),
                raise(Collections.singletonList(Issue.LEAK),
                        resolvedAt(Issue.LEAK, NOW - COOLDOWN - 1)));
    }

    // 5. The cooldown ends exactly when its time has passed
    @Test
    public void issuesToRaise_exactlyAtCooldown_isRaisedAgain() {
        assertEquals(Collections.singletonList(Issue.LEAK),
                raise(Collections.singletonList(Issue.LEAK),
                        resolvedAt(Issue.LEAK, NOW - COOLDOWN)));
    }

    // 6. The cooldown counts from the most recent resolved alert
    @Test
    public void issuesToRaise_usesMostRecentResolvedAlert() {
        assertTrue(raise(Collections.singletonList(Issue.COOLANT_LOW),
                resolvedAt(Issue.COOLANT_LOW, NOW - COOLDOWN - 5000),
                resolvedAt(Issue.COOLANT_LOW, NOW - 1000)).isEmpty());
    }

    // 7. The cooldown of one problem does not block another problem
    @Test
    public void issuesToRaise_otherIssueIsNotBlocked() {
        assertEquals(Collections.singletonList(Issue.OVER_CURRENT),
                raise(Collections.singletonList(Issue.OVER_CURRENT),
                        resolvedAt(Issue.LEAK, NOW - 1000), active(Issue.POOR_AIR)));
    }

    // 8. An open door is only information, it never alerts
    @Test
    public void issuesToRaise_doorOpen_neverAlerts() {
        assertFalse(AlertRules.isAlertable(Issue.DOOR_OPEN));
        assertTrue(raise(Collections.singletonList(Issue.DOOR_OPEN)).isEmpty());
    }

    // 9. Every warning and critical problem can alert
    @Test
    public void isAlertable_warningsAndCriticalIssues_areAlertable() {
        for (Issue issue : Issue.values()) {
            if (issue != Issue.DOOR_OPEN) {
                assertTrue(issue.name(), AlertRules.isAlertable(issue));
            }
        }
    }

    // 10. Several new problems are raised together, in the same order
    @Test
    public void issuesToRaise_severalIssues_keepsTheirOrder() {
        assertEquals(Arrays.asList(Issue.LEAK, Issue.COOLANT_LOW),
                raise(Arrays.asList(Issue.LEAK, Issue.DOOR_OPEN, Issue.COOLANT_LOW)));
    }

    // 11. A rack with no problems raises nothing
    @Test
    public void issuesToRaise_noIssues_raisesNothing() {
        assertTrue(raise(Collections.<Issue>emptyList(), active(Issue.LEAK)).isEmpty());
    }

    // 12. An active alert blocks even when an older one was resolved long ago
    @Test
    public void issuesToRaise_activeAlertBlocksEvenAfterOldResolved() {
        assertTrue(raise(Collections.singletonList(Issue.OFFLINE),
                resolvedAt(Issue.OFFLINE, NOW - COOLDOWN - 100_000),
                active(Issue.OFFLINE)).isEmpty());
    }
}
