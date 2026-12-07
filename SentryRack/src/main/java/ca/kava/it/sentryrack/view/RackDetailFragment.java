// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.view;

import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.util.Date;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.controller.RackDetailController;
import ca.kava.it.sentryrack.model.RackStatus;
import ca.kava.it.sentryrack.model.SensorNorm;

/**
 * Sensor data of one rack. Opened by tapping a rack on the Racks screen.
 * Health ring with the score in the middle, created date and last update, then one row per
 * sensor: icon, reading and a chip (Normal / Increased / Very high / Decreased, see SensorNorm).
 * Door is green when closed and red when open; the water leak sensor is green Normal or red Leak.
 * Redesign @author Anvesh Rachakonda @date 2026-12-07
 */
public class RackDetailFragment extends Fragment implements RackDetailController.Callback {

    private static final String ARG_RACK_ID = "rackId";
    private static final String ARG_RACK_NAME = "rackName";
    private static final long STALE_CHECK_INTERVAL_MS = 20_000; // 20 seconds

    private RackDetailController controller;
    private RackStatus lastRack;

    private TextView nameText;
    private TextView statusChip;
    private TextView locationText;
    private CircularProgressIndicator healthRing;
    private TextView healthValue;
    private TextView createdOnText;
    private TextView lastUpdateText;
    private SensorRow currentRow;
    private SensorRow powerRow;
    private SensorRow aqiRow;
    private SensorRow tvocRow;
    private SensorRow eco2Row;
    private SensorRow doorRow;
    private SensorRow waterRow;

    // Re-draw so an old reading turns OFFLINE without a new Firebase event
    private final Handler staleHandler = new Handler(Looper.getMainLooper());
    private final Runnable staleRunnable = new Runnable() {
        @Override
        public void run() {
            if (lastRack != null) render(lastRack);
            staleHandler.postDelayed(this, STALE_CHECK_INTERVAL_MS);
        }
    };

    public static RackDetailFragment newInstance(String rackId, String rackName) {
        RackDetailFragment fragment = new RackDetailFragment();
        Bundle args = new Bundle();
        args.putString(ARG_RACK_ID, rackId);
        args.putString(ARG_RACK_NAME, rackName);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.rack_detail_fragment, container, false);

        nameText = view.findViewById(R.id.detailName);
        statusChip = view.findViewById(R.id.detailStatusChip);
        locationText = view.findViewById(R.id.detailLocation);
        healthRing = view.findViewById(R.id.detailHealthRing);
        healthValue = view.findViewById(R.id.detailHealthValue);
        createdOnText = view.findViewById(R.id.detailCreatedOn);
        lastUpdateText = view.findViewById(R.id.detailLastUpdate);
        view.findViewById(R.id.detailEditButton).setOnClickListener(v -> openEditRack());

        currentRow = new SensorRow(view, R.id.rowCurrent, R.string.rack_detail_current,
                R.drawable.rack_detail_ic_current, R.color.sensor_icon_current);
        powerRow = new SensorRow(view, R.id.rowPower, R.string.rack_detail_power_draw,
                R.drawable.rack_detail_ic_power, R.color.sensor_icon_power);
        aqiRow = new SensorRow(view, R.id.rowAqi, R.string.rack_detail_aqi,
                R.drawable.rack_detail_ic_aqi, R.color.sensor_icon_aqi);
        tvocRow = new SensorRow(view, R.id.rowTvoc, R.string.rack_detail_tvoc,
                R.drawable.rack_detail_ic_tvoc, R.color.sensor_icon_tvoc);
        eco2Row = new SensorRow(view, R.id.rowEco2, R.string.rack_detail_eco2,
                R.drawable.rack_detail_ic_eco2, R.color.sensor_icon_eco2);
        doorRow = new SensorRow(view, R.id.rowDoor, R.string.rack_detail_door_state,
                R.drawable.rack_detail_ic_door, R.color.state_ok);
        waterRow = new SensorRow(view, R.id.rowWater, R.string.rack_detail_section_water,
                R.drawable.rack_detail_ic_water, R.color.state_ok);

        String name = getArguments() != null ? getArguments().getString(ARG_RACK_NAME) : "";
        nameText.setText(name);

        controller = new RackDetailController(this);
        return view;
    }

    // Edit name, floor and room on the Register Rack screen in edit mode - Anvesh Rachakonda 2026-12-07
    private void openEditRack() {
        Bundle args = getArguments();
        if (args == null || args.getString(ARG_RACK_ID) == null) return;
        requireActivity().getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container,
                        RegisterRackFragment.newEditInstance(args.getString(ARG_RACK_ID)))
                .addToBackStack(null)
                .commit();
    }

    @Override
    public void onStart() {
        super.onStart();
        Bundle args = getArguments();
        if (args == null || args.getString(ARG_RACK_ID) == null) return;
        controller.start(args.getString(ARG_RACK_ID), args.getString(ARG_RACK_NAME));
        staleHandler.postDelayed(staleRunnable, STALE_CHECK_INTERVAL_MS);
    }

    @Override
    public void onStop() {
        super.onStop();
        if (controller != null) controller.stop();
        staleHandler.removeCallbacks(staleRunnable);
    }

    @Override
    public void onRackChanged(RackStatus rack) {
        if (!isAdded()) return;
        lastRack = rack;
        render(rack);
    }

    @Override
    public void onCreatedAt(long createdAt) {
        if (!isAdded()) return;
        createdOnText.setText(createdAt > 0
                ? DateFormat.getMediumDateFormat(requireContext()).format(new Date(createdAt))
                : getString(R.string.rack_detail_no_value));
    }

    // The rack was deleted on another phone: leave this screen
    @Override
    public void onRackRemoved() {
        if (!isAdded()) return;
        requireActivity().getSupportFragmentManager().popBackStack();
    }

    @Override
    public void onError(String message) {
        Utility.showLongToast(getContext(), message);
    }

    private void render(RackStatus rack) {
        if (!isAdded()) return;
        Context context = requireContext();
        long staleMs = RackStatus.STALE_AFTER_MS;

        nameText.setText(rack.name);
        locationText.setText(RackIssueText.locationText(context, rack));

        // Status chip + health ring, both in the status colour
        RackStatus.Condition condition = rack.getCondition(staleMs);
        boolean stale = rack.isStale(staleMs);
        int statusColor = ContextCompat.getColor(context, RackIssueText.statusColorRes(condition, stale));
        statusChip.setText(RackIssueText.statusLabelRes(condition, stale));
        statusChip.setBackgroundTintList(ColorStateList.valueOf(statusColor));

        int score = rack.getHealthScore(staleMs);
        healthRing.setProgressCompat(score, true);
        healthRing.setIndicatorColor(statusColor);
        healthValue.setText(String.valueOf(score));

        lastUpdateText.setText(rack.timestamp == 0
                ? getString(R.string.rack_detail_never)
                : DateFormat.getTimeFormat(context).format(new Date(rack.timestamp)));

        // Sensor rows (units come from Settings > Sensor units + Decimal places)
        if (!rack.hasSensorData) {
            for (SensorRow row : new SensorRow[]{currentRow, powerRow, aqiRow, tvocRow, eco2Row,
                    doorRow, waterRow}) {
                row.showNoData();
            }
            return;
        }
        currentRow.showReading(reading(SensorUnitConverter.Sensor.CURRENT, rack.currentA),
                SensorNorm.levelOf(SensorNorm.Sensor.CURRENT, rack.currentA));
        powerRow.showReading(reading(SensorUnitConverter.Sensor.POWER, rack.powerW),
                SensorNorm.levelOf(SensorNorm.Sensor.POWER, rack.powerW));
        aqiRow.showReading(String.valueOf(rack.aqi),
                SensorNorm.levelOf(SensorNorm.Sensor.AQI, rack.aqi));
        tvocRow.showReading(reading(SensorUnitConverter.Sensor.TVOC, rack.tvoc),
                SensorNorm.levelOf(SensorNorm.Sensor.TVOC, rack.tvoc));
        eco2Row.showReading(reading(SensorUnitConverter.Sensor.ECO2, rack.eco2),
                SensorNorm.levelOf(SensorNorm.Sensor.ECO2, rack.eco2));
        doorRow.showState(rack.doorOpen ? R.string.racks_door_open : R.string.racks_door_closed,
                !rack.doorOpen);
        waterRow.showState(rack.waterLeak ? R.string.rack_detail_water_leak
                : R.string.rack_detail_water_normal, !rack.waterLeak);
    }

    private String reading(SensorUnitConverter.Sensor sensor, double value) {
        return SettingsFragment.formatReading(requireContext(), sensor, value);
    }

    /** One sensor row (rack_detail_row.xml): icon, name, reading and status chip. */
    private static final class SensorRow {
        private final ImageView icon;
        private final TextView value;
        private final TextView chip;

        SensorRow(View root, @IdRes int rowId, @StringRes int labelRes,
                  @DrawableRes int iconRes, @ColorRes int iconColorRes) {
            View row = root.findViewById(rowId);
            icon = row.findViewById(R.id.rowIcon);
            value = row.findViewById(R.id.rowValue);
            chip = row.findViewById(R.id.rowChip);
            ((TextView) row.findViewById(R.id.rowLabel)).setText(labelRes);
            icon.setImageResource(iconRes);
            tintIcon(iconColorRes);
        }

        // Measured sensors: reading + Normal / Increased / Very high / Decreased chip
        void showReading(String reading, SensorNorm.Level level) {
            Context context = chip.getContext();
            value.setVisibility(View.VISIBLE);
            value.setText(reading);
            chip.setVisibility(View.VISIBLE);
            chip.setText(RackIssueText.levelLabelRes(level));
            chip.setTextColor(ContextCompat.getColor(context, RackIssueText.levelTextColorRes(level)));
            chip.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(context, RackIssueText.levelBackgroundColorRes(level))));
        }

        // Door and water: no reading, a filled chip and icon - green when ok, red when not
        void showState(@StringRes int stateRes, boolean ok) {
            int color = ok ? R.color.state_ok : R.color.state_bad;
            value.setVisibility(View.GONE);
            chip.setVisibility(View.VISIBLE);
            chip.setText(stateRes);
            chip.setTextColor(ContextCompat.getColor(chip.getContext(), android.R.color.white));
            chip.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(chip.getContext(), color)));
            tintIcon(color);
        }

        // No readings yet: "--" and no chip
        void showNoData() {
            value.setVisibility(View.VISIBLE);
            value.setText(R.string.rack_detail_no_value);
            chip.setVisibility(View.GONE);
        }

        private void tintIcon(@ColorRes int colorRes) {
            icon.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(icon.getContext(), colorRes)));
        }
    }
}
