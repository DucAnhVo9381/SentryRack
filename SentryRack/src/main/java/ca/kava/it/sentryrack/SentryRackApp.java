// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack;

import android.app.Application;

import androidx.annotation.StringRes;

import com.google.firebase.FirebaseApp;
import com.google.firebase.database.FirebaseDatabase;

/**
 * Offline support. Runs once when the app starts, before any screen.
 * Firebase keeps a copy of the data the app has loaded on the phone, so screens
 * (Account, Racks, Dashboard...) still show the last saved data without internet,
 * and database changes made offline are sent when the phone is back online.
 * Must be called before any other FirebaseDatabase use, and only once: that is why
 * it is here and not in an Activity (an Activity would crash on its second start).
 * @author Krushna Patel
 * @date 2026-12-07
 */
public class SentryRackApp extends Application {

    private static SentryRackApp instance;

    /**
     * Text from strings.xml for classes that have no Context (models and controllers),
     * so no message is hard-coded in Java and French phones get French text.
     * Empty in plain JUnit tests, where the app is not started.
     * @author Anvesh Rachakonda
     * @date 2026-12-07
     */
    public static String text(@StringRes int resId) {
        return instance == null ? "" : instance.getString(resId);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        // Robolectric unit tests start this class without Firebase: skip there instead of crashing
        if (FirebaseApp.getApps(this).isEmpty()) return;
        FirebaseDatabase.getInstance().setPersistenceEnabled(true);
    }
}
