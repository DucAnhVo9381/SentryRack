// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.controller;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ca.kava.it.sentryrack.model.Alert;
import ca.kava.it.sentryrack.model.AlertRepository;
import ca.kava.it.sentryrack.model.AlertRules;
import ca.kava.it.sentryrack.model.RackStatus;

// Runs while the app is open (started by MainActivity). Watches the user's racks and saves
// a new alert under the rack when a problem appears. The Alerts screen only shows them.
public class AlertWatcher implements DashboardRackController.Callback {

    private static final String TAG = "AlertWatcher";
    private static final long RECHECK_MS = 20_000;         // a rack that stops sending data goes OFFLINE without any new event
    private static final long DUPLICATE_GUARD_MS = 10_000; // never save the same alert twice in a row

    private final AlertRepository repository = new AlertRepository();
    private final DashboardRackController racksController = new DashboardRackController(this);

    private final Map<String, RackStatus> racks = new HashMap<>();
    private final Map<String, List<Alert>> alertsByRack = new HashMap<>();    // only racks whose alerts have loaded
    private final Map<String, ValueEventListener> alertListeners = new HashMap<>();
    private final Map<String, Long> recentlyRaised = new HashMap<>();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable recheck = new Runnable() {
        @Override
        public void run() {
            for (String rackId : new ArrayList<>(racks.keySet())) {
                evaluate(rackId);
            }
            handler.postDelayed(this, RECHECK_MS);
        }
    };

    public void start(String uid) {
        racksController.start(uid);
        handler.postDelayed(recheck, RECHECK_MS);
    }

    public void stop() {
        racksController.stop();
        handler.removeCallbacks(recheck);
        for (String rackId : new ArrayList<>(alertListeners.keySet())) {
            stopWatchingAlerts(rackId);
        }
        racks.clear();
        alertsByRack.clear();
    }

    @Override
    public void onRacksChanged(List<RackStatus> list) {
        racks.clear();
        for (RackStatus rack : list) {
            racks.put(rack.rackId, rack);
        }

        // Listen to the alerts of new racks, stop for racks that are gone
        for (String rackId : racks.keySet()) {
            if (!alertListeners.containsKey(rackId)) {
                startWatchingAlerts(rackId);
            }
        }
        for (String rackId : new ArrayList<>(alertListeners.keySet())) {
            if (!racks.containsKey(rackId)) {
                stopWatchingAlerts(rackId);
                alertsByRack.remove(rackId);
            }
        }

        for (String rackId : racks.keySet()) {
            evaluate(rackId);
        }
    }

    @Override
    public void onError(String message) {
        Log.w(TAG, message);
    }

    private void startWatchingAlerts(String rackId) {
        ValueEventListener listener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<Alert> alerts = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    Alert alert = Alert.fromSnapshot(rackId, child);
                    if (alert != null) {
                        alerts.add(alert);
                    }
                }
                alertsByRack.put(rackId, alerts);
                evaluate(rackId);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.w(TAG, error.getMessage());
            }
        };
        alertListeners.put(rackId, listener);
        repository.alertsRef(rackId).addValueEventListener(listener);
    }

    private void stopWatchingAlerts(String rackId) {
        ValueEventListener listener = alertListeners.remove(rackId);
        if (listener != null) {
            repository.alertsRef(rackId).removeEventListener(listener);
        }
    }

    // Saves an alert for every problem of this rack that needs one
    private void evaluate(String rackId) {
        RackStatus rack = racks.get(rackId);
        List<Alert> existing = alertsByRack.get(rackId);

        // Wait until the saved alerts are loaded, or we would raise duplicates.
        // A rack that never sent data has nothing to alert on yet.
        if (rack == null || existing == null || !rack.hasSensorData) {
            return;
        }

        long now = System.currentTimeMillis();
        for (RackStatus.Issue issue : AlertRules.issuesToRaise(
                rack.getIssues(RackStatus.STALE_AFTER_MS), existing, now)) {
            String key = rackId + "|" + issue.name();
            Long last = recentlyRaised.get(key);
            if (last != null && now - last < DUPLICATE_GUARD_MS) {
                continue;
            }
            recentlyRaised.put(key, now);
            repository.create(rack.rackId, rack.name, issue, now);
        }
    }
}
