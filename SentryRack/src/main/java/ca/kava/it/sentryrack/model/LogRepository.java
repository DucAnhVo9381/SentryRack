// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.model;

import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;

import java.util.HashMap;
import java.util.Map;

// Where logs are saved and how rack logs are written. Alerts are written by rackMonitor.py.
// The paths are decided ONLY here (and in the script), so they can move later (for example under an org).
public final class LogRepository {

    private LogRepository() {
        // Only static helpers
    }

    // logs/{logId}: kept after the rack is deleted
    public static String topLevelPath(String logId) {
        return "/logs/" + logId;
    }

    // racks/{rackId}/logs/{logId}: removed together with the rack
    public static String rackPath(String rackId, String logId) {
        return "/racks/" + rackId + "/logs/" + logId;
    }

    // Live query for the Alerts and Activity screens: every log entry of one location.
    // Add ".indexOn": ["locationId"] under "logs" in the database rules so Firebase filters on the server.
    // @author Anvesh Rachakonda @date 2026-12-06
    public static Query logsForLocation(String locationId) {
        return FirebaseDatabase.getInstance().getReference().child("logs")
                .orderByChild("locationId").equalTo(locationId);
    }

    // A new id from Firebase. Nothing is written yet.
    public static String newLogId() {
        return FirebaseDatabase.getInstance().getReference().child("logs").push().getKey();
    }

    // Adds a RACK_CREATED log to a multi-path update, in both places
    public static void addRackCreated(Map<String, Object> updates, String logId, String rackId,
                                      String rackName, String locationId, String userId, long now) {
        Map<String, Object> entry = rackLogValues(LogEntry.Type.RACK_CREATED, rackId, rackName,
                locationId, userId, now);
        updates.put(topLevelPath(logId), entry);
        updates.put(rackPath(rackId, logId), entry);
    }

    // Adds a RACK_DELETED log to a multi-path update. Only the top-level copy:
    // the rack's own copy would be deleted together with the rack anyway.
    public static void addRackDeleted(Map<String, Object> updates, String logId, String rackId,
                                      String rackName, String locationId, String userId, long now) {
        updates.put(topLevelPath(logId), rackLogValues(LogEntry.Type.RACK_DELETED, rackId, rackName,
                locationId, userId, now));
    }

    static Map<String, Object> rackLogValues(LogEntry.Type type, String rackId, String rackName,
                                             String locationId, String userId, long now) {
        Map<String, Object> values = new HashMap<>();
        values.put("type", type.name());
        values.put("rackId", rackId);
        values.put("rackName", rackName);
        values.put("locationId", locationId == null ? "" : locationId);
        values.put("userId", userId);
        values.put("timestamp", now);
        return values;
    }
}
