// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.model;

import android.util.Log;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

// Reads and writes alerts in Firebase. Where alerts are stored is decided ONLY in alertsRef(),
// so moving them (for example under an organization) is a change in this one method.
public class AlertRepository {

    private static final String TAG = "AlertRepository";

    private final DatabaseReference root = FirebaseDatabase.getInstance().getReference();

    // racks/{rackId}/alerts
    public DatabaseReference alertsRef(String rackId) {
        return root.child("racks").child(rackId).child("alerts");
    }

    // Saves a new ACTIVE alert for a rack
    public void create(String rackId, String rackName, RackStatus.Issue issue, long now) {
        alertsRef(rackId).push().setValue(Alert.newAlertValues(rackName, issue, now),
                (error, ref) -> {
                    if (error != null) {
                        Log.w(TAG, "Could not save alert: " + error.getMessage());
                    }
                });
    }
}
