// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.controller;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import ca.kava.it.sentryrack.model.RackStatus;

// Live sensor readings of ONE rack (latest/{rackId}) for the rack detail screen
public class RackDetailController {

    public interface Callback {
        void onRackChanged(RackStatus rack);

        void onError(String message);
    }

    private final DatabaseReference root = FirebaseDatabase.getInstance().getReference();
    private final Callback callback;
    private DatabaseReference latestRef;
    private ValueEventListener listener;

    public RackDetailController(Callback callback) {
        this.callback = callback;
    }

    public void start(String rackId, String name) {
        stop();
        latestRef = root.child("latest").child(rackId);
        listener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                callback.onRackChanged(snapshot.exists()
                        ? RackStatus.fromSnapshot(rackId, name, "", "", snapshot)
                        : RackStatus.placeholder(rackId, name));
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                callback.onError(error.getMessage());
            }
        };
        latestRef.addValueEventListener(listener);
    }

    public void stop() {
        if (latestRef != null && listener != null) {
            latestRef.removeEventListener(listener);
        }
        latestRef = null;
        listener = null;
    }
}
