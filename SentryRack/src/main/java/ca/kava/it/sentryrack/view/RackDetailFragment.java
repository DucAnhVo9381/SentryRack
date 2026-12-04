// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.view;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import java.util.Date;
import java.util.List;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.controller.RackDetailController;
import ca.kava.it.sentryrack.model.RackStatus;

// Sensor data of one rack. Opened by tapping a rack on the Racks screen.
public class RackDetailFragment extends Fragment implements RackDetailController.Callback {

    private static final String ARG_RACK_ID = "rackId";
    private static final String ARG_RACK_NAME = "rackName";
    private static final long STALE_CHECK_INTERVAL_MS = 20_000; // 20 seconds

    private RackDetailController controller;
    private RackStatus lastRack;

    private TextView nameText;
    private TextView statusChip;
    private TextView lastUpdateText;
    private TextView issuesText;
    private TextView simulatedText;
    private ProgressBar healthProgress;
    private TextView healthValue;
    private TextView coolantValue;
    private TextView currentValue;
    private TextView powerValue;
    private TextView doorValue;
    private TextView aqiValue;
    private TextView tvocValue;
    private TextView eco2Value;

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
        lastUpdateText = view.findViewById(R.id.detailLastUpdate);
        issuesText = view.findViewById(R.id.detailIssues);
        simulatedText = view.findViewById(R.id.detailSimulated);
        healthProgress = view.findViewById(R.id.detailHealthProgress);
        healthValue = view.findViewById(R.id.detailHealthValue);

        coolantValue = bindRow(view, R.id.rowCoolant, R.string.rack_detail_coolant_level);
        currentValue = bindRow(view, R.id.rowCurrent, R.string.rack_detail_current);
        powerValue = bindRow(view, R.id.rowPower, R.string.rack_detail_power_draw);
        doorValue = bindRow(view, R.id.rowDoor, R.string.rack_detail_door_state);
        aqiValue = bindRow(view, R.id.rowAqi, R.string.rack_detail_aqi);
        tvocValue = bindRow(view, R.id.rowTvoc, R.string.rack_detail_tvoc);
        eco2Value = bindRow(view, R.id.rowEco2, R.string.rack_detail_eco2);

        String name = getArguments() != null ? getArguments().getString(ARG_RACK_NAME) : "";
        nameText.setText(name);

        controller = new RackDetailController(this);
        return view;
    }

    // Each row is the same small layout: label on the left, value on the right
    private TextView bindRow(View root, @IdRes int rowId, @StringRes int labelRes) {
        View row = root.findViewById(rowId);
        ((TextView) row.findViewById(R.id.rowLabel)).setText(labelRes);
        return row.findViewById(R.id.rowValue);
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
    public void onError(String message) {
        if (getContext() != null) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
        }
    }

    private void render(RackStatus rack) {
        if (!isAdded()) return;
        long staleMs = RackStatus.STALE_AFTER_MS;

        nameText.setText(rack.name);

        // Status chip + health score
        RackStatus.Condition condition = rack.getCondition(staleMs);
        boolean stale = rack.isStale(staleMs);
        statusChip.setText(RackIssueText.statusLabelRes(condition, stale));
        statusChip.setBackgroundColor(ContextCompat.getColor(requireContext(),
                RackIssueText.statusColorRes(condition, stale)));

        int score = rack.getHealthScore(staleMs);
        healthProgress.setProgress(score);
        healthValue.setText(String.valueOf(score));

        simulatedText.setVisibility(rack.simulated ? View.VISIBLE : View.GONE);

        // Last update time
        if (rack.timestamp == 0) {
            lastUpdateText.setText(R.string.rack_detail_never);
        } else {
            String time = DateFormat.getTimeFormat(requireContext()).format(new Date(rack.timestamp));
            lastUpdateText.setText(getString(R.string.rack_detail_last_update, time));
        }

        // Problems, one per line
        List<RackStatus.Issue> issues = rack.getIssues(staleMs);
        if (issues.isEmpty()) {
            issuesText.setText(R.string.rack_detail_no_issues);
        } else {
            StringBuilder text = new StringBuilder();
            for (RackStatus.Issue issue : issues) {
                if (text.length() > 0) text.append('\n');
                text.append("• ").append(getString(RackIssueText.messageRes(issue)));
            }
            issuesText.setText(text);
        }

        // Sensor values (units come from Settings > Sensor units + Decimal places)
        if (!rack.hasSensorData) {
            String none = getString(R.string.rack_detail_no_value);
            coolantValue.setText(none);
            currentValue.setText(none);
            powerValue.setText(none);
            doorValue.setText(none);
            aqiValue.setText(none);
            tvocValue.setText(none);
            eco2Value.setText(none);
            return;
        }
        coolantValue.setText(SettingsFragment.formatReading(
                requireContext(), SensorUnitConverter.Sensor.COOLANT, rack.coolantLevel));
        currentValue.setText(SettingsFragment.formatReading(
                requireContext(), SensorUnitConverter.Sensor.CURRENT, rack.currentA));
        powerValue.setText(SettingsFragment.formatReading(
                requireContext(), SensorUnitConverter.Sensor.POWER, rack.powerW));
        doorValue.setText(rack.doorOpen ? R.string.racks_door_open : R.string.racks_door_closed);
        aqiValue.setText(String.valueOf(rack.aqi));
        tvocValue.setText(SettingsFragment.formatReading(
                requireContext(), SensorUnitConverter.Sensor.TVOC, rack.tvoc));
        eco2Value.setText(SettingsFragment.formatReading(
                requireContext(), SensorUnitConverter.Sensor.ECO2, rack.eco2));
    }
}
