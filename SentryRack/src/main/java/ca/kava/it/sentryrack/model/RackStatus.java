// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.model;

import com.google.firebase.database.DataSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class RackStatus {
    public static final long STALE_AFTER_MS = 60_000;

    // Health thresholds (same units the sensor script sends: % tank, A, ppb, AQI 1-5)
    public static final double COOLANT_OVERFLOW_PCT = 90;
    public static final double COOLANT_LOW_PCT = 15;
    public static final double CURRENT_HIGH_A = 8;
    public static final double CURRENT_CRITICAL_A = 10;
    public static final int AQI_ELEVATED = 3;
    public static final int AQI_POOR = 4;
    public static final int TVOC_ELEVATED = 250;
    public static final int TVOC_POOR = 400;

    public enum Condition { HEALTHY, WARNING, CRITICAL }

    // Every problem a rack can have. penalty = points removed from the health score.
    public enum Issue {
        LEAK(50, Condition.CRITICAL),
        COOLANT_OVERFLOW(30, Condition.CRITICAL),
        OVER_CURRENT(30, Condition.CRITICAL),
        POOR_AIR(30, Condition.CRITICAL),
        OFFLINE(100, Condition.WARNING),
        COOLANT_LOW(20, Condition.WARNING),
        HIGH_CURRENT(10, Condition.WARNING),
        ELEVATED_AIR(10, Condition.WARNING),
        DOOR_OPEN(10, Condition.HEALTHY);   // information only, score drops but rack stays healthy

        public final int penalty;
        public final Condition severity;

        Issue(int penalty, Condition severity) {
            this.penalty = penalty;
            this.severity = severity;
        }
    }

    public final String rackId;
    public final String name;
    public final String floorName;
    public final String roomName;
    public final long timestamp;
    public final boolean simulated;
    public final boolean hasSensorData;
    public final double coolantLevel;
    public final boolean leak;
    public final double currentA;
    public final double powerW;
    public final boolean doorOpen;
    public final int aqi;
    public final int tvoc;
    public final int eco2;

    public RackStatus(String rackId, String name, String floorName, String roomName, long timestamp, boolean simulated,
                      boolean hasSensorData,
                      double coolantLevel,
                      boolean leak, double currentA, double powerW, boolean doorOpen,
                      int aqi, int tvoc, int eco2) {
        this.rackId = rackId;
        this.name = name;
        this.floorName = floorName;
        this.roomName = roomName;
        this.timestamp = timestamp;
        this.simulated = simulated;
        this.hasSensorData = hasSensorData;
        this.coolantLevel = coolantLevel;
        this.leak = leak;
        this.currentA = currentA;
        this.powerW = powerW;
        this.doorOpen = doorOpen;
        this.aqi = aqi;
        this.tvoc = tvoc;
        this.eco2 = eco2;
    }

    public static RackStatus placeholder(String rackId, String name) {
        return new RackStatus(rackId, name, "", "", 0, false, false,
                0, false, 0, 0, false, 0, 0, 0);
    }

    public static RackStatus fromSnapshot(String rackId, String name, String floorName, String roomName, DataSnapshot s) {
        return new RackStatus(
                rackId,
                name,
                floorName,
                roomName,
                num(s.child("timestamp").getValue()).longValue(),
                Boolean.TRUE.equals(s.child("simulated").getValue(Boolean.class)),
                s.child("coolantLevel").exists() || s.child("current").exists()
                        || s.child("door").exists() || s.child("airQuality").exists(),
                num(s.child("coolantLevel").child("value").getValue()).doubleValue(),
                Boolean.TRUE.equals(s.child("coolantLevel").child("leak").getValue(Boolean.class)),
                num(s.child("current").child("value").getValue()).doubleValue(),
                num(s.child("current").child("powerW").getValue()).doubleValue(),
                Boolean.TRUE.equals(s.child("door").child("open").getValue(Boolean.class)),
                num(s.child("airQuality").child("aqi").getValue()).intValue(),
                num(s.child("airQuality").child("tvoc").getValue()).intValue(),
                num(s.child("airQuality").child("eco2").getValue()).intValue());
    }

    private static Number num(Object val) {
        if (val instanceof Number) {
            return (Number) val;
        }
        return 0;
    }

    public boolean isStale(long maxAgeMs) {
        return timestamp == 0 || System.currentTimeMillis() - timestamp > maxAgeMs;
    }

    // All current problems, most serious first. A leak is always reported, even when
    // the readings are old. Other sensor values are ignored once the rack is offline.
    public List<Issue> getIssues(long staleMs) {
        List<Issue> issues = new ArrayList<>();
        if (leak) {
            issues.add(Issue.LEAK);
        }
        if (isStale(staleMs)) {
            issues.add(Issue.OFFLINE);
            return issues;
        }
        if (!hasSensorData) {
            return issues;
        }
        if (coolantLevel >= COOLANT_OVERFLOW_PCT) {
            issues.add(Issue.COOLANT_OVERFLOW);
        } else if (coolantLevel <= COOLANT_LOW_PCT) {
            issues.add(Issue.COOLANT_LOW);
        }
        if (currentA >= CURRENT_CRITICAL_A) {
            issues.add(Issue.OVER_CURRENT);
        } else if (currentA >= CURRENT_HIGH_A) {
            issues.add(Issue.HIGH_CURRENT);
        }
        if (aqi >= AQI_POOR || tvoc >= TVOC_POOR) {
            issues.add(Issue.POOR_AIR);
        } else if (aqi >= AQI_ELEVATED || tvoc >= TVOC_ELEVATED) {
            issues.add(Issue.ELEVATED_AIR);
        }
        if (doorOpen) {
            issues.add(Issue.DOOR_OPEN);
        }
        issues.sort((a, b) -> b.severity.compareTo(a.severity));
        return issues;
    }

    // Worst severity among the issues
    public Condition getCondition(long staleMs) {
        Condition worst = Condition.HEALTHY;
        for (Issue issue : getIssues(staleMs)) {
            if (issue.severity.compareTo(worst) > 0) {
                worst = issue.severity;
            }
        }
        return worst;
    }

    // 100 minus the penalty of every issue, never below 0. An offline rack scores 0.
    public int getHealthScore(long staleMs) {
        if (isStale(staleMs)) {
            return 0;
        }
        int score = 100;
        for (Issue issue : getIssues(staleMs)) {
            score -= issue.penalty;
        }
        return Math.max(0, score);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RackStatus)) return false;
        RackStatus r = (RackStatus) o;
        return timestamp == r.timestamp && simulated == r.simulated
                && hasSensorData == r.hasSensorData
                && Double.compare(coolantLevel, r.coolantLevel) == 0
                && leak == r.leak && Double.compare(currentA, r.currentA) == 0
                && Double.compare(powerW, r.powerW) == 0 && doorOpen == r.doorOpen
                && aqi == r.aqi && tvoc == r.tvoc && eco2 == r.eco2
                && rackId.equals(r.rackId) && Objects.equals(name, r.name)
                && Objects.equals(floorName, r.floorName)
                && Objects.equals(roomName, r.roomName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(rackId, name, floorName, roomName, timestamp, simulated, hasSensorData, coolantLevel, leak, currentA,
                powerW, doorOpen, aqi, tvoc, eco2);
    }
}
