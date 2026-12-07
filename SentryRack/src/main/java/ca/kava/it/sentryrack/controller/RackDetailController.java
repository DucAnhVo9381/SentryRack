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

import ca.kava.it.sentryrack.model.LogEntry;
import ca.kava.it.sentryrack.model.RackStatus;

// Live data of ONE rack for the rack detail screen:
//   latest/{rackId}  sensor readings and health report
//   racks/{rackId}   name, floor, room and the "rack created" log (created date)
// Name, floor and room are live too, so the screen updates after the rack is edited.
public class RackDetailController {

    public interface Callback {
        void onRackChanged(RackStatus rack);

        // Time of the rack's RACK_CREATED log entry (0 when the rack has none)
        void onCreatedAt(long createdAt);

        // The rack was deleted while the screen was open
        void onRackRemoved();

        void onError(String message);
    }

    private final DatabaseReference root = FirebaseDatabase.getInstance().getReference();
    private final Callback callback;
    private DatabaseReference latestRef;
    private ValueEventListener listener;

    // Rack details - @author Anvesh Rachakonda @date 2026-12-07
    private DatabaseReference rackRef;
    private ValueEventListener rackListener;
    private RackStatus readings;
    private String name = "";
    private String floorName = "";
    private String roomName = "";

    public RackDetailController(Callback callback) {
        this.callback = callback;
    }

    public void start(String rackId, String name) {
        stop();
        this.name = name == null ? "" : name;
        latestRef = root.child("latest").child(rackId);
        listener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                readings = snapshot.exists()
                        ? RackStatus.fromSnapshot(rackId, RackDetailController.this.name, "", "", snapshot)
                        : RackStatus.placeholder(rackId, RackDetailController.this.name);
                publish();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                callback.onError(error.getMessage());
            }
        };
        latestRef.addValueEventListener(listener);
        listenToRack(rackId);
    }

    public void stop() {
        if (latestRef != null && listener != null) {
            latestRef.removeEventListener(listener);
        }
        if (rackRef != null && rackListener != null) {
            rackRef.removeEventListener(rackListener);
        }
        latestRef = null;
        listener = null;
        rackRef = null;
        rackListener = null;
        readings = null;
    }

    // Name, floor, room and created date of the rack, kept up to date
    private void listenToRack(String rackId) {
        rackRef = root.child("racks").child(rackId);
        rackListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot rack) {
                if (!rack.exists()) {
                    callback.onRackRemoved();
                    return;
                }
                String newName = rack.child("name").getValue(String.class);
                if (newName != null) name = newName;
                callback.onCreatedAt(createdAt(rack.child("logs")));
                loadPlaceNames(rack.child("floorId").getValue(String.class),
                        rack.child("roomId").getValue(String.class));
                publish();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                callback.onError(error.getMessage());
            }
        };
        rackRef.addValueEventListener(rackListener);
    }

    // The rack keeps its own copy of its logs: the RACK_CREATED one is the creation date
    private static long createdAt(DataSnapshot logs) {
        long created = 0;
        for (DataSnapshot child : logs.getChildren()) {
            LogEntry entry = LogEntry.fromSnapshot(child);
            if (entry != null && entry.type == LogEntry.Type.RACK_CREATED
                    && (created == 0 || entry.timestamp < created)) {
                created = entry.timestamp;
            }
        }
        return created;
    }

    // floors/{floorId}/name and rooms/{roomId}/name (read once each time the rack changes)
    private void loadPlaceNames(String floorId, String roomId) {
        DatabaseReference current = rackRef;
        if (floorId != null) {
            root.child("floors").child(floorId).child("name").get().addOnSuccessListener(s -> {
                if (current != rackRef) return;        // screen closed or another rack meanwhile
                floorName = s.getValue() == null ? "" : String.valueOf(s.getValue());
                publish();
            });
        }
        if (roomId != null) {
            root.child("rooms").child(roomId).child("name").get().addOnSuccessListener(s -> {
                if (current != rackRef) return;
                roomName = s.getValue() == null ? "" : String.valueOf(s.getValue());
                publish();
            });
        }
    }

    private void publish() {
        if (readings != null) {
            callback.onRackChanged(readings.withDetails(name, floorName, roomName));
        }
    }
}
