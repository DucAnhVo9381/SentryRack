// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.view;

import androidx.annotation.ColorRes;
import androidx.annotation.StringRes;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.model.RackStatus;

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
            case COOLANT_OVERFLOW:
                return R.string.issue_coolant_overflow;
            case COOLANT_LOW:
                return R.string.issue_coolant_low;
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
}
