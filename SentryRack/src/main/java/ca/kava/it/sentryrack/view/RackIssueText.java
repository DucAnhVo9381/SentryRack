// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.view;

import android.content.Context;

import androidx.annotation.ColorRes;
import androidx.annotation.StringRes;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.model.RackStatus;
import ca.kava.it.sentryrack.model.SensorNorm;

// Text and colours for rack problems and status chips, shared by the Racks list and the rack detail screen
public final class RackIssueText {

    private RackIssueText() {
        // Only static helpers
    }

    @StringRes
    public static int messageRes(RackStatus.Issue issue) {
        switch (issue) {
            case LEAK:
                return R.string.issue_leak;
            case OVER_CURRENT:
                return R.string.issue_over_current;
            case HIGH_CURRENT:
                return R.string.issue_high_current;
            case POOR_AIR:
                return R.string.issue_poor_air;
            case ELEVATED_AIR:
                return R.string.issue_elevated_air;
            case DOOR_OPEN:
                return R.string.issue_door_open;
            case OFFLINE:
            default:
                return R.string.issue_offline;
        }
    }

    // Chip text: CRITICAL, OFFLINE (warning because no recent readings), WARNING or Healthy
    @StringRes
    public static int statusLabelRes(RackStatus.Condition condition, boolean stale) {
        if (condition == RackStatus.Condition.CRITICAL) {
            return R.string.racks_status_critical;
        }
        if (condition == RackStatus.Condition.WARNING) {
            return stale ? R.string.racks_status_offline : R.string.racks_status_warning;
        }
        return R.string.racks_status_healthy;
    }

    @ColorRes
    public static int statusColorRes(RackStatus.Condition condition, boolean stale) {
        if (condition == RackStatus.Condition.CRITICAL) {
            return R.color.status_critical;
        }
        if (condition == RackStatus.Condition.WARNING) {
            return stale ? R.color.status_offline : R.color.status_warning;
        }
        return R.color.status_healthy;
    }

    // "Floor 1 • Room A", or only the part we have. Racks list and rack details.
    // The user types only "1" and "A" when registering; the words are added here (EN/FR).
    // @author Anvesh Rachakonda @date 2026-12-07
    public static String locationText(Context context, RackStatus r) {
        return locationText(context, r.floorName, r.roomName);
    }

    // Same text from the names alone (alert push notification)
    public static String locationText(Context context, String floorName, String roomName) {
        boolean hasFloor = floorName != null && !floorName.isEmpty();
        boolean hasRoom = roomName != null && !roomName.isEmpty();
        String floor = hasFloor ? context.getString(R.string.racks_floor_name, floorName) : "";
        String room = hasRoom ? context.getString(R.string.racks_room_name, roomName) : "";
        if (hasFloor && hasRoom) {
            return floor + " • " + room;
        }
        return hasFloor ? floor : room;
    }

    // Sensor chips on rack details: Normal / Increased / Very high / Decreased
    @StringRes
    public static int levelLabelRes(SensorNorm.Level level) {
        switch (level) {
            case DECREASED:
                return R.string.sensor_level_decreased;
            case INCREASED:
                return R.string.sensor_level_increased;
            case VERY_HIGH:
                return R.string.sensor_level_very_high;
            case NORMAL:
            default:
                return R.string.sensor_level_normal;
        }
    }

    @ColorRes
    public static int levelTextColorRes(SensorNorm.Level level) {
        switch (level) {
            case DECREASED:
                return R.color.level_decreased_text;
            case INCREASED:
                return R.color.level_increased_text;
            case VERY_HIGH:
                return R.color.level_very_high_text;
            case NORMAL:
            default:
                return R.color.level_normal_text;
        }
    }

    @ColorRes
    public static int levelBackgroundColorRes(SensorNorm.Level level) {
        switch (level) {
            case DECREASED:
                return R.color.level_decreased_bg;
            case INCREASED:
                return R.color.level_increased_bg;
            case VERY_HIGH:
                return R.color.level_very_high_bg;
            case NORMAL:
            default:
                return R.color.level_normal_bg;
        }
    }
}
