// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack.model;

import androidx.annotation.NonNull;

import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Usage analytics for the development team (Deliverable 5 #38-44).
 * Counts how often ALL users open a screen or press a button, in Firebase:
 *   analytics/{event}/{UTC hour "yyyyMMddHH"} = count
 * The web page in /web adds up the hours for "last 24 hrs" and "last 7 days".
 * Nothing is shown in the app (#41).
 * @author Anvesh Rachakonda
 * @date 2026-12-02
 */
public final class AnalyticsRepository {

    public static final String EVENT_HOME_SCREEN = "home_screen";
    public static final String EVENT_SETTINGS_SCREEN = "settings_screen";
    public static final String EVENT_VIEW_ALL_BUTTON = "view_all_button";

    private static final String NODE = "analytics";
    private static final String HOUR_PATTERN = "yyyyMMddHH";

    private AnalyticsRepository() {
        // Only static helpers
    }

    /**
     * Adds 1 to this event's counter for the current hour.
     * ServerValue.increment() is done by Firebase itself, so two phones counting
     * at the same time never overwrite each other. Offline counts are sent later.
     */
    public static void log(@NonNull String event) {
        FirebaseDatabase.getInstance().getReference(NODE)
                .child(event)
                .child(hourKey(System.currentTimeMillis()))
                .setValue(ServerValue.increment(1));
    }

    /** 2 Dec 2026 14:35 UTC -> "2026120214" (always UTC, so every phone uses the same hours). */
    @NonNull
    public static String hourKey(long timeMillis) {
        SimpleDateFormat format = new SimpleDateFormat(HOUR_PATTERN, Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new Date(timeMillis));
    }
}