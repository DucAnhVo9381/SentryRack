// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack;

import android.app.Application;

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

    @Override
    public void onCreate() {
        super.onCreate();
        // Robolectric unit tests start this class without Firebase: skip there instead of crashing
        if (FirebaseApp.getApps(this).isEmpty()) return;
        FirebaseDatabase.getInstance().setPersistenceEnabled(true);
    }
}
