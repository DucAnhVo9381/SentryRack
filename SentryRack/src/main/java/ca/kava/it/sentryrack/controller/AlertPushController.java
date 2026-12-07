// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack.controller;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.messaging.FirebaseMessaging;

/**
 * Alert push notifications (Firebase Cloud Messaging).
 * rackMonitor.py sends every WARNING / CRITICAL alert to the topic of the rack's
 * building: "alerts_{locationId}". The phone joins the topic of every building
 * the user belongs to, so the push arrives even when the app is closed.
 * @author Anvesh Rachakonda
 * @date 2026-12-07
 */
public final class AlertPushController {

    public static final String TOPIC_PREFIX = "alerts_";   // same as rackMonitor.py

    private AlertPushController() {
        // Only static helpers
    }

    public static String topicFor(String locationId) {
        return TOPIC_PREFIX + locationId;
    }

    /** Joins the topic of every building of the user. Safe to call on every app start. */
    public static void subscribe(String uid) {
        if (uid == null || uid.trim().isEmpty()) return;
        FirebaseDatabase.getInstance().getReference()
                .child("users").child(uid).child("locations").get()
                .addOnSuccessListener(snapshot -> {
                    for (DataSnapshot location : snapshot.getChildren()) {
                        FirebaseMessaging.getInstance().subscribeToTopic(topicFor(location.getKey()));
                    }
                });
    }

    /** Logout: deleting the phone's push token also leaves every topic. */
    public static void unsubscribeAll() {
        FirebaseMessaging.getInstance().deleteToken();
    }
}
