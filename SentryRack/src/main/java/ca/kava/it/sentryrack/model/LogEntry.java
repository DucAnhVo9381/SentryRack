// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.model;

import com.google.firebase.database.DataSnapshot;

// One entry of the log. Saved twice: logs/{logId} (kept after a rack is deleted)
// and racks/{rackId}/logs/{logId} (removed together with the rack).
//   ALERT         raised by rackMonitor.py, ACTIVE until a user acknowledges it, then RESOLVED
//   RACK_CREATED  a user registered a rack
//   RACK_DELETED  a user deleted a rack
//   RACK_EDITED   a user changed the rack's name, floor or room (Anvesh Rachakonda 2026-12-07)
public class LogEntry {

    public enum Type { ALERT, RACK_CREATED, RACK_DELETED, RACK_EDITED }

    public enum Status { ACTIVE, RESOLVED }

    public final String id;
    public final Type type;
    public final String rackId;
    public final String rackName;            // name at that time, so old entries stay readable
    public final String locationId;          // who may see the entry (access rules use this)
    public final long timestamp;
    public final String userId;              // who did it; null for alerts raised by the script

    // Alerts only (null / 0 for the other types)
    public final RackStatus.Issue issue;
    public final RackStatus.Condition severity;
    public final Status status;
    public final long resolvedAt;
    public final String resolvedBy;

    public LogEntry(String id, Type type, String rackId, String rackName, String locationId,
                    long timestamp, String userId, RackStatus.Issue issue,
                    RackStatus.Condition severity, Status status, long resolvedAt, String resolvedBy) {
        this.id = id;
        this.type = type;
        this.rackId = rackId;
        this.rackName = rackName;
        this.locationId = locationId;
        this.timestamp = timestamp;
        this.userId = userId;
        this.issue = issue;
        this.severity = severity;
        this.status = status;
        this.resolvedAt = resolvedAt;
        this.resolvedBy = resolvedBy;
    }

    // Returns null when the saved data is not a valid entry (unknown type or issue, for example)
    public static LogEntry fromSnapshot(DataSnapshot s) {
        try {
            Type type = Type.valueOf(text(s.child("type")));
            RackStatus.Issue issue = null;
            RackStatus.Condition severity = null;
            Status status = null;
            if (type == Type.ALERT) {
                issue = RackStatus.Issue.valueOf(text(s.child("issue")));
                severity = RackStatus.Condition.valueOf(text(s.child("severity")));
                status = Status.valueOf(text(s.child("status")));
            }
            return new LogEntry(
                    s.getKey(),
                    type,
                    text(s.child("rackId")),
                    text(s.child("rackName")),
                    text(s.child("locationId")),
                    num(s.child("timestamp").getValue()),
                    optionalText(s.child("userId")),
                    issue,
                    severity,
                    status,
                    num(s.child("resolvedAt").getValue()),
                    optionalText(s.child("resolvedBy")));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // Alerts screen: alerts nobody has acknowledged yet
    public boolean isActiveAlert() {
        return type == Type.ALERT && status == Status.ACTIVE;
    }

    // Activity screen: rack created, rack deleted, and alerts that were resolved
    public boolean showsInActivity() {
        return type != Type.ALERT || status == Status.RESOLVED;
    }

    // When it happened for the Activity list: the resolve time for a resolved alert
    public long activityTime() {
        return type == Type.ALERT && status == Status.RESOLVED && resolvedAt > 0 ? resolvedAt : timestamp;
    }

    private static String text(DataSnapshot s) {
        Object value = s.getValue();
        return value == null ? "" : String.valueOf(value);
    }

    private static String optionalText(DataSnapshot s) {
        Object value = s.getValue();
        return value == null ? null : String.valueOf(value);
    }

    private static long num(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : 0;
    }
}
