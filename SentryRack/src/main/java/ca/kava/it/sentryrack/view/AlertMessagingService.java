// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack.view;

import android.Manifest;
import android.app.ActivityManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Map;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.model.RackStatus;

/**
 * Shows a phone notification for a WARNING or CRITICAL alert sent by rackMonitor.py
 * while the app is not in use, e.g. "Critical: Leak detected" / "R-101 • Floor 2 • Room 201".
 * The text is built here, so it follows the phone language (EN/FR).
 * Tapping it opens the Alerts screen. While the app is on screen the bell badge is enough.
 * @author Anvesh Rachakonda
 * @date 2026-12-07
 */
public class AlertMessagingService extends FirebaseMessagingService {

    public static final String EXTRA_OPEN_ALERTS = "open_alerts";
    private static final String CHANNEL_ID = "rack_alerts";

    @Override
    public void onMessageReceived(@NonNull RemoteMessage message) {
        Map<String, String> data = message.getData();
        RackStatus.Issue issue = parse(RackStatus.Issue.class, data.get("issue"));
        RackStatus.Condition severity = parse(RackStatus.Condition.class, data.get("severity"));
        if (issue == null || (severity != RackStatus.Condition.CRITICAL
                && severity != RackStatus.Condition.WARNING)) {
            return;
        }
        if (appOnScreen() || !canNotify()) return;

        String title = getString(severity == RackStatus.Condition.CRITICAL
                        ? R.string.push_title_critical : R.string.push_title_warning,
                getString(RackIssueText.messageRes(issue)));
        String rackName = data.get("rackName") == null ? "" : data.get("rackName");
        String location = RackIssueText.locationText(this, data.get("floorName"), data.get("roomName"));
        String body = location.isEmpty() ? rackName
                : getString(R.string.alert_item_rack_line, rackName, location);

        Intent open = new Intent(this, MainActivity.class)
                .putExtra(EXTRA_OPEN_ALERTS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent tap = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        createChannel();
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.toolbar_alerts_ic)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setContentIntent(tap)
                .setAutoCancel(true);

        // One notification per alert (a new alert never replaces an older one)
        String logId = data.get("logId");
        int id = logId != null ? logId.hashCode() : (int) System.currentTimeMillis();
        NotificationManagerCompat.from(this).notify(id, builder.build());
    }

    // true while SentryRack is visible: the bell badge already shows the alert
    private boolean appOnScreen() {
        ActivityManager.RunningAppProcessInfo info = new ActivityManager.RunningAppProcessInfo();
        ActivityManager.getMyMemoryState(info);
        return info.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND;
    }

    // Android 13+: the user must allow notifications (MainActivity asks with location)
    private boolean canNotify() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void createChannel() {
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                getString(R.string.push_channel_name), NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription(getString(R.string.push_channel_description));
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) manager.createNotificationChannel(channel);   // no-op if it exists
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String name) {
        try {
            return name == null ? null : Enum.valueOf(type, name);
        } catch (IllegalArgumentException e) {
            return null;   // unknown value from an older or newer script
        }
    }
}
