// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.model;

import java.util.ArrayList;
import java.util.List;

// Decides when a rack problem becomes a NEW alert. No Firebase or Android code here.
public final class AlertRules {

    // After an alert is resolved, the same problem on the same rack can alert again after this time
    public static final long COOLDOWN_MS = 5 * 60 * 1000;

    private AlertRules() {
        // Only static helpers
    }

    // Warnings and critical problems alert. Information-only issues (door open) do not.
    public static boolean isAlertable(RackStatus.Issue issue) {
        return issue.severity != RackStatus.Condition.HEALTHY;
    }

    // Which of the rack's current issues need a new alert right now?
    // Not when the same issue already has an ACTIVE alert,
    // and not until the cooldown is over since that issue was last resolved.
    public static List<RackStatus.Issue> issuesToRaise(List<RackStatus.Issue> currentIssues,
                                                      List<Alert> existingAlerts, long now) {
        List<RackStatus.Issue> toRaise = new ArrayList<>();
        for (RackStatus.Issue issue : currentIssues) {
            if (!isAlertable(issue)) {
                continue;
            }
            if (hasActiveAlert(issue, existingAlerts) || isCoolingDown(issue, existingAlerts, now)) {
                continue;
            }
            toRaise.add(issue);
        }
        return toRaise;
    }

    private static boolean hasActiveAlert(RackStatus.Issue issue, List<Alert> alerts) {
        for (Alert alert : alerts) {
            if (alert.issue == issue && alert.status == Alert.Status.ACTIVE) {
                return true;
            }
        }
        return false;
    }

    private static boolean isCoolingDown(RackStatus.Issue issue, List<Alert> alerts, long now) {
        long lastResolved = 0;
        for (Alert alert : alerts) {
            if (alert.issue == issue && alert.status == Alert.Status.RESOLVED) {
                lastResolved = Math.max(lastResolved, alert.resolvedAt);
            }
        }
        return lastResolved > 0 && now - lastResolved < COOLDOWN_MS;
    }
}
