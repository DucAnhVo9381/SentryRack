// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.model;

import com.google.firebase.database.DataSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

// Newest readings of one rack (latest/{rackId}).
// The condition, health score and issues are decided by rackMonitor.py and saved in
// latest/{rackId}/status. The app only shows them. It decides one thing itself: OFFLINE.
public class RackStatus {
    public static final long STALE_AFTER_MS = 60_000;

    public enum Condition { HEALTHY, WARNING, CRITICAL }

    // Names must match the issue names written by rackMonitor.py (OFFLINE is decided by the app)
    public enum Issue {
        LEAK, COOLANT_OVERFLOW, COOLANT_LOW, OVER_CURRENT, HIGH_CURRENT,
        POOR_AIR, ELEVATED_AIR, DOOR_OPEN, OFFLINE
    }

    // What rackMonitor.py reported in latest/{rackId}/status
    public static final class HealthReport {
        public final Condition condition;
        public final int healthScore;          // 0 to 100
        public final List<Issue> issues;       // most serious first

        public HealthReport(Condition condition, int healthScore, List<Issue> issues) {
            this.condition = condition;
            this.healthScore = Math.max(0, Math.min(100, healthScore));
            this.issues = Collections.unmodifiableList(new ArrayList<>(issues));
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof HealthReport)) return false;
            HealthReport r = (HealthReport) o;
            return condition == r.condition && healthScore == r.healthScore && issues.equals(r.issues);
        }

        @Override
        public int hashCode() {
            return Objects.hash(condition, healthScore, issues);
        }
    }

    public final String rackId;
    public final String name;
    public final String floorName;
    public final String roomName;
    public final long timestamp;
    public final boolean hasSensorData;
    public final double coolantLevel;
    public final boolean leak;
    public final double currentA;
    public final double powerW;
    public final boolean doorOpen;
    public final int aqi;
    public final int tvoc;
    public final int eco2;
    public final HealthReport report;          // null when the script has not reported yet

    public RackStatus(String rackId, String name, String floorName, String roomName, long timestamp,
                      boolean hasSensorData,
                      double coolantLevel,boolean leak, double currentA, double powerW, boolean doorOpen,
                      int aqi, int tvoc, int eco2, HealthReport report) {
        this.rackId = rackId;
        this.name = name;
        this.floorName = floorName;
        this.roomName = roomName;
        this.timestamp = timestamp;
        this.hasSensorData = hasSensorData;
        this.coolantLevel = coolantLevel;
        this.leak = leak;
        this.currentA = currentA;
        this.powerW = powerW;
        this.doorOpen = doorOpen;
        this.aqi = aqi;
        this.tvoc = tvoc;
        this.eco2 = eco2;
        this.report = report;
    }

    public static RackStatus placeholder(String rackId, String name) {
        return new RackStatus(rackId, name, "", "", 0, false,
                0, false, 0, 0, false, 0, 0, 0, null);
    }

    public static RackStatus fromSnapshot(String rackId, String name, String floorName, String roomName, DataSnapshot s) {
        return new RackStatus(
                rackId,
                name,
                floorName,
                roomName,
                num(s.child("timestamp").getValue()).longValue(),
                s.child("coolantLevel").exists() || s.child("current").exists()
                        || s.child("door").exists() || s.child("airQuality").exists(),
                num(s.child("coolantLevel").child("value").getValue()).doubleValue(),
                num(s.child("current").child("value").getValue()).doubleValue(),
                num(s.child("current").child("powerW").getValue()).doubleValue(),
                Boolean.TRUE.equals(s.child("door").child("open").getValue(Boolean.class)),
                num(s.child("airQuality").child("aqi").getValue()).intValue(),
                num(s.child("airQuality").child("tvoc").getValue()).intValue(),
                num(s.child("airQuality").child("eco2").getValue()).intValue(),
                readReport(s.child("status")));
    }

    // Reads latest/{rackId}/status. Returns null when it is missing or not understood.
    private static HealthReport readReport(DataSnapshot status) {
        if (!status.exists()) {
            return null;
        }
        try {
            Condition condition = Condition.valueOf(String.valueOf(status.child("condition").getValue()));
            int score = num(status.child("healthScore").getValue()).intValue();
            List<Issue> issues = new ArrayList<>();
            // The script leaves "issues" out when there are none
            for (DataSnapshot child : status.child("issues").getChildren()) {
                try {
                    issues.add(Issue.valueOf(String.valueOf(child.getValue())));
                } catch (IllegalArgumentException ignored) {
                    // An issue this version of the app does not know: skip it
                }
            }
            return new HealthReport(condition, score, issues);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static Number num(Object val) {
        if (val instanceof Number) {
            return (Number) val;
        }
        return 0;
    }

    // Same readings and report, other name (the name arrives after the first readings)
    public RackStatus withName(String newName) {
        return new RackStatus(rackId, newName, timestamp, hasSensorData, coolantLevel,
                currentA, powerW, doorOpen, aqi, tvoc, eco2, report);
    }

    public boolean isStale(long maxAgeMs) {
        return timestamp == 0 || System.currentTimeMillis() - timestamp > maxAgeMs;
    }

    // OFFLINE rack: the script's other issues cannot be trusted any more.
    // A leak is the exception, it stays visible so nobody misses it.
    public List<Issue> getIssues(long staleMs) {
        if (isStale(staleMs)) {
            List<Issue> offline = new ArrayList<>();
            if (reportedIssue(Issue.LEAK)) {
                offline.add(Issue.LEAK);
            }
            offline.add(Issue.OFFLINE);
            return offline;
        }
        return report == null ? Collections.<Issue>emptyList() : report.issues;
    }

    public Condition getCondition(long staleMs) {
        if (isStale(staleMs)) {
            return reportedIssue(Issue.LEAK) ? Condition.CRITICAL : Condition.WARNING;
        }
        return report == null ? Condition.HEALTHY : report.condition;
    }

    public int getHealthScore(long staleMs) {
        if (isStale(staleMs)) {
            return 0;
        }
        return report == null ? 100 : report.healthScore;
    }

    private boolean reportedIssue(Issue issue) {
        return report != null && report.issues.contains(issue);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RackStatus)) return false;
        RackStatus r = (RackStatus) o;
        return timestamp == r.timestamp
                && hasSensorData == r.hasSensorData
                && Double.compare(coolantLevel, r.coolantLevel) == 0
                && Double.compare(currentA, r.currentA) == 0
                && Double.compare(powerW, r.powerW) == 0 && doorOpen == r.doorOpen
                && aqi == r.aqi && tvoc == r.tvoc && eco2 == r.eco2
                && rackId.equals(r.rackId) && Objects.equals(name, r.name)
                && Objects.equals(floorName, r.floorName)
                && Objects.equals(roomName, r.roomName)
                && Objects.equals(report, r.report);
    }

    @Override
    public int hashCode() {
        return Objects.hash(rackId, name, floorName, roomName, timestamp, hasSensorData, coolantLevel, leak, currentA,
                powerW, doorOpen, aqi, tvoc, eco2, report);
    }
}
