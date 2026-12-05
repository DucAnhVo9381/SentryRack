// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.model;

import com.google.firebase.database.DataSnapshot;

import java.util.HashMap;
import java.util.Map;

// One alert of one rack, saved at racks/{rackId}/alerts/{alertId}.
// ACTIVE until a user acknowledges it, then RESOLVED (kept as history).
public class Alert {

    public enum Status { ACTIVE, RESOLVED }

    public final String id;
    public final String rackId;
    public final String rackName;        // name when the alert was raised, so old alerts stay readable
    public final RackStatus.Issue issue;
    public final Status status;
    public final long createdAt;
    public final long resolvedAt;        // 0 while ACTIVE
    public final String resolvedBy;      // user id, null while ACTIVE

    public Alert(String id, String rackId, String rackName, RackStatus.Issue issue,
                 Status status, long createdAt, long resolvedAt, String resolvedBy) {
        this.id = id;
        this.rackId = rackId;
        this.rackName = rackName;
        this.issue = issue;
        this.status = status;
        this.createdAt = createdAt;
        this.resolvedAt = resolvedAt;
        this.resolvedBy = resolvedBy;
    }

    // Returns null when the saved data is not a valid alert (unknown issue, for example)
    public static Alert fromSnapshot(String rackId, DataSnapshot s) {
        try {
            RackStatus.Issue issue = RackStatus.Issue.valueOf(
                    String.valueOf(s.child("issue").getValue()));
            Status status = Status.valueOf(String.valueOf(s.child("status").getValue()));
            String resolvedBy = s.child("resolvedBy").getValue() == null
                    ? null : String.valueOf(s.child("resolvedBy").getValue());
            return new Alert(
                    s.getKey(),
                    rackId,
                    String.valueOf(s.child("rackName").getValue()),
                    issue,
                    status,
                    num(s.child("createdAt").getValue()),
                    num(s.child("resolvedAt").getValue()),
                    resolvedBy);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // The values saved when a new alert is raised
    public static Map<String, Object> newAlertValues(String rackName, RackStatus.Issue issue, long now) {
        Map<String, Object> values = new HashMap<>();
        values.put("issue", issue.name());
        values.put("severity", issue.severity.name());
        values.put("status", Status.ACTIVE.name());
        values.put("rackName", rackName);
        values.put("createdAt", now);
        return values;
    }

    private static long num(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : 0;
    }
}
