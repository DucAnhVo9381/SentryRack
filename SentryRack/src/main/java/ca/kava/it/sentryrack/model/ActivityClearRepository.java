// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack.model;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;

/**
 * "Clear my activity" for one user: users/{uid}/activityClearedAt.
 * Only this time is saved. No log entry is ever deleted, so teammates still see everything.
 * @author Krushna Patel
 * @date 2026-12-07
 */
public final class ActivityClearRepository {

    public interface ClearedAtListener {
        void onClearedAt(long clearedAt);   // 0 when the user never cleared
    }

    private ActivityClearRepository() {
        // Only static helpers
    }

    static DatabaseReference ref(String uid) {
        return FirebaseDatabase.getInstance().getReference()
                .child("users").child(uid).child("activityClearedAt");
    }

    /** Live cleared time. Keep the returned listener and pass it to stop(). */
    public static ValueEventListener listen(String uid, ClearedAtListener listener) {
        ValueEventListener valueListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                Object value = snapshot.getValue();
                listener.onClearedAt(value instanceof Number ? ((Number) value).longValue() : 0);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                // Not critical: without it the Activity list simply shows everything
            }
        };
        ref(uid).addValueEventListener(valueListener);
        return valueListener;
    }

    public static void stop(String uid, ValueEventListener listener) {
        if (uid != null && listener != null) ref(uid).removeEventListener(listener);
    }

    /** Clear: hides every entry up to now (server time, same clock as resolved alerts). */
    public static void clearNow(String uid, LogRepository.ResultCallback callback) {
        ref(uid).setValue(ServerValue.TIMESTAMP).addOnCompleteListener(task ->
                callback.onResult(task.isSuccessful(),
                        task.getException() == null ? null : task.getException().getMessage()));
    }

    /** Undo: puts back the cleared time from before (0 = never cleared, removes the value). */
    public static void restore(String uid, long previousClearedAt, LogRepository.ResultCallback callback) {
        DatabaseReference ref = ref(uid);
        (previousClearedAt > 0 ? ref.setValue(previousClearedAt) : ref.removeValue())
                .addOnCompleteListener(task -> callback.onResult(task.isSuccessful(),
                        task.getException() == null ? null : task.getException().getMessage()));
    }
}
