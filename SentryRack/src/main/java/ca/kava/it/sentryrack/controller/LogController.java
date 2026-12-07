// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.controller;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.SentryRackApp;
import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import ca.kava.it.sentryrack.model.LogEntry;
import ca.kava.it.sentryrack.model.LogRepository;
import ca.kava.it.sentryrack.model.RackStatus;

/**
 * Reads the log entries of every location the signed-in user belongs to, live.
 * Used by the Alerts screen (active alerts) and the Activity screen (history).
 *   users/{uid}/locations  ->  logs where locationId == that location
 * Any change in Firebase (new alert, acknowledged alert, rack created or deleted)
 * is sent to the screen straight away through Callback.onLogsChanged().
 * @author Anvesh Rachakonda
 * @date 2026-12-06
 */
public class LogController {

    public interface Callback {
        void onLogsChanged(List<LogEntry> entries);   // all entries, newest first
        void onError(String message);
    }

    private final DatabaseReference root = FirebaseDatabase.getInstance().getReference();
    private final Callback callback;

    // One live query per location
    private final Map<String, Query> locationQueries = new HashMap<>();
    private final Map<String, ValueEventListener> locationListeners = new HashMap<>();
    private final Map<String, List<LogEntry>> entriesByLocation = new HashMap<>();

    private DatabaseReference userLocationsRef;
    private ValueEventListener userLocationsListener;

    public LogController(Callback callback) {
        this.callback = callback;
    }

    /** Starts listening. Call from onStart() / onViewCreated(). */
    public void start(String uid) {
        stop();
        if (uid == null || uid.trim().isEmpty()) {
            callback.onError(SentryRackApp.text(R.string.error_not_signed_in));
            return;
        }
        userLocationsRef = root.child("users").child(uid).child("locations");
        userLocationsListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                Set<String> ids = new HashSet<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    ids.add(child.getKey());
                }
                updateLocations(ids);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                callback.onError(error.getMessage());
            }
        };
        userLocationsRef.addValueEventListener(userLocationsListener);
    }

    /** Stops every listener. Call from onStop() / onDestroyView(). */
    public void stop() {
        if (userLocationsRef != null && userLocationsListener != null) {
            userLocationsRef.removeEventListener(userLocationsListener);
        }
        for (String id : new ArrayList<>(locationQueries.keySet())) {
            removeLocation(id);
        }
        entriesByLocation.clear();
        userLocationsRef = null;
        userLocationsListener = null;
    }

    // Adds listeners for new locations and removes the ones the user left
    private void updateLocations(Set<String> ids) {
        for (String id : new ArrayList<>(locationQueries.keySet())) {
            if (!ids.contains(id)) removeLocation(id);
        }
        for (String id : ids) {
            if (!locationQueries.containsKey(id)) addLocation(id);
        }
        if (ids.isEmpty()) publish();   // no locations yet -> empty screens
    }

    private void addLocation(String locationId) {
        Query query = LogRepository.logsForLocation(locationId);
        ValueEventListener listener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<LogEntry> entries = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    LogEntry entry = LogEntry.fromSnapshot(child);
                    if (entry != null) entries.add(entry);   // damaged entries are skipped
                }
                entriesByLocation.put(locationId, entries);
                publish();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                callback.onError(error.getMessage());
            }
        };
        locationQueries.put(locationId, query);
        locationListeners.put(locationId, listener);
        query.addValueEventListener(listener);
    }

    private void removeLocation(String locationId) {
        Query query = locationQueries.remove(locationId);
        ValueEventListener listener = locationListeners.remove(locationId);
        if (query != null && listener != null) query.removeEventListener(listener);
        entriesByLocation.remove(locationId);
    }

    private void publish() {
        List<LogEntry> all = new ArrayList<>();
        for (List<LogEntry> entries : entriesByLocation.values()) {
            all.addAll(entries);
        }
        Collections.sort(all, (a, b) -> Long.compare(b.timestamp, a.timestamp));
        callback.onLogsChanged(all);
    }

    /** Acknowledge button: the alert becomes RESOLVED (both copies) and moves to Activity. */
    public void acknowledge(LogEntry alert, String uid, LogRepository.ResultCallback result) {
        if (uid == null || alert == null || !alert.isActiveAlert()) {
            result.onResult(false, SentryRackApp.text(R.string.error_not_signed_in));
            return;
        }
        LogRepository.resolveAlert(alert.id, alert.rackId, uid, result);
    }

    //--- FILTERS (plain Java, easy to unit test) ---

    /** Alerts screen: active alerts only, critical first, then newest first. */
    public static List<LogEntry> activeAlerts(List<LogEntry> all) {
        List<LogEntry> result = new ArrayList<>();
        for (LogEntry entry : all) {
            if (entry.isActiveAlert()) result.add(entry);
        }
        Collections.sort(result, (a, b) -> {
            int bySeverity = Integer.compare(rank(b.severity), rank(a.severity));
            return bySeverity != 0 ? bySeverity : Long.compare(b.timestamp, a.timestamp);
        });
        return result;
    }

    /** Activity screen filter (same order as R.array.activity_filters). */
    public enum ActivityFilter { ALL, RACK_CREATED, RACK_DELETED, RACK_EDITED, ALERT_RESOLVED }

    /** Activity screen with the spinner filter applied. */
    public static List<LogEntry> activity(List<LogEntry> all, ActivityFilter filter) {
        List<LogEntry> result = new ArrayList<>();
        for (LogEntry entry : activity(all)) {
            if (filter == ActivityFilter.ALL
                    || (filter == ActivityFilter.RACK_CREATED && entry.type == LogEntry.Type.RACK_CREATED)
                    || (filter == ActivityFilter.RACK_DELETED && entry.type == LogEntry.Type.RACK_DELETED)
                    || (filter == ActivityFilter.RACK_EDITED && entry.type == LogEntry.Type.RACK_EDITED)
                    || (filter == ActivityFilter.ALERT_RESOLVED && entry.type == LogEntry.Type.ALERT)) {
                result.add(entry);
            }
        }
        return result;
    }

    /** Activity screen: rack created, deleted, edited and resolved alerts, newest first. */
    public static List<LogEntry> activity(List<LogEntry> all) {
        List<LogEntry> result = new ArrayList<>();
        for (LogEntry entry : all) {
            if (entry.showsInActivity()) result.add(entry);
        }
        Collections.sort(result, (a, b) -> Long.compare(b.activityTime(), a.activityTime()));
        return result;
    }

    private static int rank(RackStatus.Condition severity) {
        if (severity == RackStatus.Condition.CRITICAL) return 2;
        if (severity == RackStatus.Condition.WARNING) return 1;
        return 0;
    }
}
