// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack.model;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.SentryRackApp;
import androidx.annotation.NonNull;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.Transaction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class RackRepository {

    public interface Callback {
        void onSuccess(String rackId, String roomId);
        void onDuplicateRack();
        void onError(String message);
    }

    // Used to report delete success/failure back to the caller
    public interface DeleteRackCallback {
        void onSuccess();
        void onError(String message);
    }

    // Edit rack - @author Anvesh Rachakonda @date 2026-12-07
    public interface UpdateRackCallback {
        void onSuccess();
        void onDuplicateRack();
        void onError(String message);
    }

    public interface RackDetailsCallback {
        void onLoaded(String rackName, String floorName, String roomName);
        void onError(String message);
    }

    private static class Existing {
        String locationId;
        String buildingId;
        String floorId;
        String roomId;
    }

    private final DatabaseReference rootRef;

    public RackRepository() {
        this.rootRef = FirebaseDatabase.getInstance().getReference();
    }

    public static void initializeLatestFromTemplate(String rackId, Consumer<String> onError) {
        DatabaseReference root = FirebaseDatabase.getInstance().getReference();
        root.child("sensorTemplate").get().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                Exception error = task.getException();
                onError.accept(error != null ? error.getMessage()
                        : SentryRackApp.text(R.string.error_sensor_template));
                return;
            }

            DataSnapshot template = task.getResult();
            if (!template.exists() || !template.hasChildren()) return;

            Map<String, Object> initialReadings = copyObject(template);
            initialReadings.put("timestamp", 0L);
            root.child("latest").child(rackId).runTransaction(new Transaction.Handler() {
                @NonNull
                @Override
                public Transaction.Result doTransaction(@NonNull MutableData currentData) {
                    if (currentData.getValue() == null) {
                        currentData.setValue(initialReadings);
                    }
                    return Transaction.success(currentData);
                }

                @Override
                public void onComplete(DatabaseError error, boolean committed,
                                       DataSnapshot currentData) {
                    if (error != null) onError.accept(error.getMessage());
                }
            });
        });
    }

    private static Map<String, Object> copyObject(DataSnapshot snapshot) {
        Map<String, Object> values = new HashMap<>();
        for (DataSnapshot child : snapshot.getChildren()) {
            if (child.hasChildren()) {
                values.put(child.getKey(), copyObject(child));
            } else {
                values.put(child.getKey(), child.getValue());
            }
        }
        return values;
    }

    public void registerRack(RackRegistration request, Callback callback) {
        Existing found = new Existing();

        firstChildKey("users/" + request.uid + "/locations")
                .continueWithTask(task -> {
                    found.locationId = task.getResult();
                    return found.locationId == null ? Tasks.<String>forResult(null)
                            : firstChildKey("locations/" + found.locationId + "/buildings");
                })
                .continueWithTask(task -> {
                    found.buildingId = task.getResult();
                    return found.buildingId == null ? Tasks.<String>forResult(null)
                            : findChildByName("buildings/" + found.buildingId + "/floors",
                            "floors", request.floorName);
                })
                .continueWithTask(task -> {
                    found.floorId = task.getResult();
                    return found.floorId == null ? Tasks.<String>forResult(null)
                            : findChildByName("floors/" + found.floorId + "/rooms",
                            "rooms", request.roomName);
                })
                .continueWithTask(task -> {
                    found.roomId = task.getResult();
                    return found.roomId == null ? Tasks.<String>forResult(null)
                            : findChildByName("rooms/" + found.roomId + "/racks",
                            "racks", request.rackName);
                })
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        Exception e = task.getException();
                        callback.onError(e != null ? e.getMessage() : SentryRackApp.text(R.string.error_unknown));
                        return;
                    }
                    if (task.getResult() != null) {
                        callback.onDuplicateRack();
                        return;
                    }
                    writeRack(request, found, callback);
                });
    }
    private void writeRack(RackRegistration r, Existing found, Callback callback) {
        String locationId = found.locationId != null ? found.locationId : newKey("locations");
        String buildingId = found.buildingId != null ? found.buildingId : newKey("buildings");
        String floorId = found.floorId != null ? found.floorId : newKey("floors");
        String roomId = found.roomId != null ? found.roomId : newKey("rooms");
        String rackId = newKey("racks");

        Map<String, Object> updates = new HashMap<>();

        if (found.locationId == null) {
            updates.put("/locations/" + locationId + "/name", r.locationName);
            updates.put("/locations/" + locationId + "/members/" + r.uid, r.role);
            updates.put("/users/" + r.uid + "/locations/" + locationId, true);
        }
        if (found.buildingId == null) {
            updates.put("/buildings/" + buildingId + "/locationId", locationId);
            updates.put("/buildings/" + buildingId + "/name", r.buildingName);
            updates.put("/buildings/" + buildingId + "/members/" + r.uid, r.role);
            updates.put("/locations/" + locationId + "/buildings/" + buildingId, true);
            updates.put("/users/" + r.uid + "/buildings/" + buildingId, true);
        }
        if (found.floorId == null) {
            String base = "/floors/" + floorId + "/";
            updates.put(base + "buildingId", buildingId);
            updates.put(base + "locationId", locationId);
            updates.put(base + "name", r.floorName);
            if (r.floorLevel != null) {
                updates.put(base + "level", r.floorLevel);
            }
            updates.put("/buildings/" + buildingId + "/floors/" + floorId, true);
        }
        if (found.roomId == null) {
            String base = "/rooms/" + roomId + "/";
            updates.put(base + "floorId", floorId);
            updates.put(base + "buildingId", buildingId);
            updates.put(base + "locationId", locationId);
            updates.put(base + "name", r.roomName);
            updates.put("/floors/" + floorId + "/rooms/" + roomId, true);
        }

        String rackBase = "/racks/" + rackId + "/";
        updates.put(rackBase + "roomId", roomId);
        updates.put(rackBase + "floorId", floorId);
        updates.put(rackBase + "buildingId", buildingId);
        updates.put(rackBase + "locationId", locationId);
        updates.put(rackBase + "name", r.rackName);
        updates.put(rackBase + "online", false);
        updates.put(rackBase + "lastSeen", 0);
        updates.put("/rooms/" + roomId + "/racks/" + rackId, true);

        // Activity log: rack created (saved in the same atomic update)
        LogRepository.addRackCreated(updates, LogRepository.newLogId(), rackId, r.rackName,
                locationId, r.uid, System.currentTimeMillis());

        rootRef.child("sensorTemplate").get().addOnCompleteListener(templateTask -> {
            if (!templateTask.isSuccessful()) {
                Exception error = templateTask.getException();
                callback.onError(error != null ? error.getMessage()
                        : SentryRackApp.text(R.string.error_sensor_template));
                return;
            }
            DataSnapshot template = templateTask.getResult();
            if (template.exists() && template.hasChildren()) {
                Map<String, Object> initialReadings = copyObject(template);
                initialReadings.put("timestamp", 0L);
                updates.put("/latest/" + rackId, initialReadings);
            }
            rootRef.updateChildren(updates, (error, ref) -> {
                if (error != null) {
                    callback.onError(error.getMessage());
                } else {
                    callback.onSuccess(rackId, roomId);
                }
            });
        });
    }

    private Task<String> firstChildKey(String path) {
        return rootRef.child(path).get().continueWith(task -> {
            Iterator<DataSnapshot> children = task.getResult().getChildren().iterator();
            return children.hasNext() ? children.next().getKey() : null;
        });
    }

    private Task<String> findChildByName(String indexPath, String nodeName, String name) {
        return rootRef.child(indexPath).get().continueWithTask(task -> {
            List<Task<DataSnapshot>> reads = new ArrayList<>();
            for (DataSnapshot child : task.getResult().getChildren()) {
                reads.add(rootRef.child(nodeName).child(child.getKey()).child("name").get());
            }
            return Tasks.whenAllSuccess(reads).continueWith(done -> {
                for (Object result : done.getResult()) {
                    DataSnapshot nameSnapshot = (DataSnapshot) result;
                    Object value = nameSnapshot.getValue();
                    if (value != null && name.equalsIgnoreCase(value.toString())) {
                        return nameSnapshot.getRef().getParent().getKey();
                    }
                }
                return null;
            });
        });
    }
    private String newKey(String node) {
        return rootRef.child(node).push().getKey();
    }


    // Deletes a rack and removes all Firebase references to it + cascade delete if necessaryg
    public void deleteRack(String rackId, String userId, DeleteRackCallback callback) {
        rootRef.child("racks").child(rackId).get()
                .addOnSuccessListener(rack -> {
                    String roomId = rack.child("roomId").getValue(String.class);
                    String floorId = rack.child("floorId").getValue(String.class);
                    String buildingId = rack.child("buildingId").getValue(String.class);
                    String locationId = rack.child("locationId").getValue(String.class);
                    String rackName = rack.child("name").getValue(String.class);

                    Map<String, Object> updates = new HashMap<>();
                    updates.put("/racks/" + rackId, null);    // rack details and the rack's own copy of its logs
                    updates.put("/latest/" + rackId, null);
                    updates.put("/history/" + rackId, null);

                    // Activity log: rack deleted. The top-level logs of this rack stay, they are its history.
                    LogRepository.addRackDeleted(updates, LogRepository.newLogId(), rackId,
                            rackName != null ? rackName : rackId, locationId, userId,
                            System.currentTimeMillis());

                    if (roomId == null || floorId == null
                            || buildingId == null || locationId == null) {
                        if (roomId != null) {
                            updates.put("/rooms/" + roomId + "/racks/" + rackId, null);
                        }
                        commitDelete(updates, callback);
                        return;
                    }
                    Task<DataSnapshot> roomRacks =
                            rootRef.child("rooms").child(roomId).child("racks").get();
                    Task<DataSnapshot> floorRooms =
                            rootRef.child("floors").child(floorId).child("rooms").get();
                    Task<DataSnapshot> buildingFloors =
                            rootRef.child("buildings").child(buildingId).child("floors").get();
                    Task<DataSnapshot> buildingMembers =
                            rootRef.child("buildings").child(buildingId).child("members").get();

                    Tasks.whenAllSuccess(roomRacks, floorRooms, buildingFloors, buildingMembers)
                            .addOnSuccessListener(results -> {
                                DataSnapshot racksInRoom = (DataSnapshot) results.get(0);
                                DataSnapshot roomsInFloor = (DataSnapshot) results.get(1);
                                DataSnapshot floorsInBuilding = (DataSnapshot) results.get(2);
                                DataSnapshot members = (DataSnapshot) results.get(3);

                                boolean roomEmpty = isOnlyChild(racksInRoom, rackId);
                                boolean floorEmpty = roomEmpty && isOnlyChild(roomsInFloor, roomId);
                                boolean buildingEmpty = floorEmpty
                                        && isOnlyChild(floorsInBuilding, floorId);

                                if (!roomEmpty) {
                                    updates.put("/rooms/" + roomId + "/racks/" + rackId, null);
                                } else {
                                    updates.put("/rooms/" + roomId, null);
                                    if (!floorEmpty) {
                                        updates.put("/floors/" + floorId + "/rooms/" + roomId, null);
                                    }
                                }
                                if (floorEmpty) {
                                    updates.put("/floors/" + floorId, null);
                                    if (!buildingEmpty) {
                                        updates.put("/buildings/" + buildingId + "/floors/" + floorId, null);
                                    }
                                }
                                if (buildingEmpty) {
                                    updates.put("/buildings/" + buildingId, null);
                                    updates.put("/locations/" + locationId + "/buildings/" + buildingId, null);
                                    // Remove the building from every member's own index
                                    for (DataSnapshot member : members.getChildren()) {
                                        updates.put("/users/" + member.getKey()
                                                + "/buildings/" + buildingId, null);
                                    }
                                }

                                commitDelete(updates, callback);
                            })
                            .addOnFailureListener(e -> callback.onError(e.getMessage()));
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    private static boolean isOnlyChild(DataSnapshot node, String key) {
        return node.getChildrenCount() == 0
                || (node.getChildrenCount() == 1 && node.hasChild(key));
    }

    // Runs all deletions as one atomic Firebase update
    private void commitDelete(Map<String, Object> updates, DeleteRackCallback callback) {
        rootRef.updateChildren(updates, (error, ref) -> {
            if (error != null) {
                callback.onError(error.getMessage());
            } else {
                callback.onSuccess();
            }
        });
    }

    //--- EDIT RACK (name, floor, room) - @author Anvesh Rachakonda @date 2026-12-07 ---

    /** Current name, floor name and room name of a rack (to fill the Edit Rack form). */
    public void loadRackDetails(String rackId, RackDetailsCallback callback) {
        rootRef.child("racks").child(rackId).get().addOnSuccessListener(rack -> {
            if (!rack.exists()) {
                callback.onError(SentryRackApp.text(R.string.error_rack_not_found));
                return;
            }
            String floorId = rack.child("floorId").getValue(String.class);
            String roomId = rack.child("roomId").getValue(String.class);
            Task<DataSnapshot> floor = rootRef.child("floors").child(String.valueOf(floorId))
                    .child("name").get();
            Task<DataSnapshot> room = rootRef.child("rooms").child(String.valueOf(roomId))
                    .child("name").get();
            Tasks.whenAllSuccess(floor, room).addOnSuccessListener(results -> callback.onLoaded(
                    rack.child("name").getValue(String.class),
                    ((DataSnapshot) results.get(0)).getValue(String.class),
                    ((DataSnapshot) results.get(1)).getValue(String.class)))
                    .addOnFailureListener(e -> callback.onError(e.getMessage()));
        }).addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    /**
     * Renames a rack and/or moves it to another floor and room of the same building, in one
     * atomic update. A floor or room that does not exist yet is created (same as registering).
     * The old room, and its floor, are removed when the rack was the last thing in them
     * (same rule as delete). A RACK_EDITED entry is added to the Activity log.
     */
    public void updateRack(String rackId, String rackName, String floorName, Integer floorLevel,
                           String roomName, String userId, UpdateRackCallback callback) {
        rootRef.child("racks").child(rackId).get().addOnSuccessListener(rack -> {
            String oldRoomId = rack.child("roomId").getValue(String.class);
            String oldFloorId = rack.child("floorId").getValue(String.class);
            String buildingId = rack.child("buildingId").getValue(String.class);
            String locationId = rack.child("locationId").getValue(String.class);
            if (!rack.exists() || buildingId == null) {
                callback.onError(SentryRackApp.text(R.string.error_rack_not_found));
                return;
            }

            Existing target = new Existing();
            findChildByName("buildings/" + buildingId + "/floors", "floors", floorName)
                    .continueWithTask(task -> {
                        target.floorId = task.getResult();
                        return target.floorId == null ? Tasks.<String>forResult(null)
                                : findChildByName("floors/" + target.floorId + "/rooms",
                                "rooms", roomName);
                    })
                    .continueWithTask(task -> {
                        target.roomId = task.getResult();
                        return target.roomId == null ? Tasks.<String>forResult(null)
                                : findChildByName("rooms/" + target.roomId + "/racks",
                                "racks", rackName);
                    })
                    .addOnCompleteListener(task -> {
                        if (!task.isSuccessful()) {
                            Exception e = task.getException();
                            callback.onError(e != null ? e.getMessage() : SentryRackApp.text(R.string.error_unknown));
                            return;
                        }
                        String sameName = task.getResult();
                        if (sameName != null && !sameName.equals(rackId)) {
                            callback.onDuplicateRack();   // another rack in that room has this name
                            return;
                        }
                        Map<String, Object> updates = new HashMap<>();
                        String floorId = target.floorId != null ? target.floorId : newKey("floors");
                        String roomId = target.roomId != null ? target.roomId : newKey("rooms");
                        if (target.floorId == null) {
                            String base = "/floors/" + floorId + "/";
                            updates.put(base + "buildingId", buildingId);
                            updates.put(base + "locationId", locationId);
                            updates.put(base + "name", floorName);
                            if (floorLevel != null) updates.put(base + "level", floorLevel);
                            updates.put("/buildings/" + buildingId + "/floors/" + floorId, true);
                        }
                        if (target.roomId == null) {
                            String base = "/rooms/" + roomId + "/";
                            updates.put(base + "floorId", floorId);
                            updates.put(base + "buildingId", buildingId);
                            updates.put(base + "locationId", locationId);
                            updates.put(base + "name", roomName);
                            updates.put("/floors/" + floorId + "/rooms/" + roomId, true);
                        }
                        String rackBase = "/racks/" + rackId + "/";
                        updates.put(rackBase + "name", rackName);
                        updates.put(rackBase + "floorId", floorId);
                        updates.put(rackBase + "roomId", roomId);
                        updates.put("/rooms/" + roomId + "/racks/" + rackId, true);
                        LogRepository.addRackEdited(updates, LogRepository.newLogId(), rackId,
                                rackName, locationId, userId, System.currentTimeMillis());

                        if (oldRoomId == null || oldRoomId.equals(roomId) || oldFloorId == null) {
                            commitUpdate(updates, callback);
                        } else {
                            leaveOldRoom(updates, rackId, oldRoomId, oldFloorId, floorId,
                                    buildingId, callback);
                        }
                    });
        }).addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    // The rack moves out of its old room: remove the room (and its floor) when they become empty
    private void leaveOldRoom(Map<String, Object> updates, String rackId, String oldRoomId,
                              String oldFloorId, String newFloorId, String buildingId,
                              UpdateRackCallback callback) {
        Task<DataSnapshot> roomRacks = rootRef.child("rooms").child(oldRoomId).child("racks").get();
        Task<DataSnapshot> floorRooms = rootRef.child("floors").child(oldFloorId).child("rooms").get();
        Tasks.whenAllSuccess(roomRacks, floorRooms).addOnSuccessListener(results -> {
            boolean roomEmpty = isOnlyChild((DataSnapshot) results.get(0), rackId);
            boolean floorEmpty = roomEmpty && !oldFloorId.equals(newFloorId)
                    && isOnlyChild((DataSnapshot) results.get(1), oldRoomId);
            if (!roomEmpty) {
                updates.put("/rooms/" + oldRoomId + "/racks/" + rackId, null);
            } else {
                updates.put("/rooms/" + oldRoomId, null);
                if (!floorEmpty) {
                    updates.put("/floors/" + oldFloorId + "/rooms/" + oldRoomId, null);
                }
            }
            if (floorEmpty) {
                updates.put("/floors/" + oldFloorId, null);
                updates.put("/buildings/" + buildingId + "/floors/" + oldFloorId, null);
            }
            commitUpdate(updates, callback);
        }).addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    private void commitUpdate(Map<String, Object> updates, UpdateRackCallback callback) {
        rootRef.updateChildren(updates, (error, ref) -> {
            if (error != null) {
                callback.onError(error.getMessage());
            } else {
                callback.onSuccess();
            }
        });
    }
}