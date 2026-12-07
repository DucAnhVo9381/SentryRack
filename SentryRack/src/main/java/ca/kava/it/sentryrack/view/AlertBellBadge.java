// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack.view;

import android.content.Context;
import android.graphics.Color;

import androidx.annotation.OptIn;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.badge.BadgeUtils;
import com.google.android.material.badge.ExperimentalBadgeUtils;

import java.util.List;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.controller.LogController;
import ca.kava.it.sentryrack.model.LogEntry;
import ca.kava.it.sentryrack.model.RackStatus;

/**
 * Number of active alerts on the toolbar bell, live from Firebase.
 * Red when any alert is critical, amber when they are all warnings.
 * Hidden when there are no active alerts or the Alerts screen is open.
 * An alert only leaves the count when it is acknowledged on the Alerts screen.
 * @author Anvesh Rachakonda
 * @date 2026-12-07
 */
public class AlertBellBadge implements LogController.Callback {

    private static final int MAX_NUMBER = 99;   // shows "99+" above this

    private final Context context;
    private final MaterialToolbar toolbar;
    private final BadgeDrawable badge;
    private final LogController logController = new LogController(this);

    private int count;
    private boolean onAlertsScreen;

    public AlertBellBadge(Context context, MaterialToolbar toolbar) {
        this.context = context;
        this.toolbar = toolbar;
        badge = BadgeDrawable.create(context);
        badge.setMaxNumber(MAX_NUMBER);
        badge.setVisible(false);
    }

    /** Call from onCreateOptionsMenu(): puts the badge on the bell once the menu is drawn. */
    @OptIn(markerClass = ExperimentalBadgeUtils.class)
    public void attach() {
        toolbar.post(() -> {
            BadgeUtils.detachBadgeDrawable(badge, toolbar, R.id.toolbar_alerts);
            BadgeUtils.attachBadgeDrawable(badge, toolbar, R.id.toolbar_alerts);
        });
    }

    /** Call from onStart(). */
    public void start(String uid) {
        logController.start(uid);
    }

    /** Call from onStop(). */
    public void stop() {
        logController.stop();
    }

    /** No badge while the user is looking at the Alerts screen. */
    public void setOnAlertsScreen(boolean onAlertsScreen) {
        this.onAlertsScreen = onAlertsScreen;
        refresh();
    }

    @Override
    public void onLogsChanged(List<LogEntry> entries) {
        List<LogEntry> active = LogController.activeAlerts(entries);
        count = active.size();
        // activeAlerts() puts critical first, so the first one tells the colour
        boolean critical = count > 0 && active.get(0).severity == RackStatus.Condition.CRITICAL;
        badge.setBackgroundColor(ContextCompat.getColor(context,
                critical ? R.color.state_bad : R.color.status_warning));
        badge.setBadgeTextColor(critical ? Color.WHITE : Color.BLACK);
        refresh();
    }

    @Override
    public void onError(String message) {
        // The bell is only a hint: keep the last count, the Alerts screen shows errors
    }

    private void refresh() {
        badge.setNumber(count);
        badge.setVisible(count > 0 && !onAlertsScreen);
    }
}
