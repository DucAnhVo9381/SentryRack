// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack.view;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.controller.ActivityListAdapter;
import ca.kava.it.sentryrack.controller.AuthController;
import ca.kava.it.sentryrack.controller.LogController;
import ca.kava.it.sentryrack.model.LogEntry;
import ca.kava.it.sentryrack.model.UserData;

// Time range chips and "Clear my activity" - Krushna Patel 2026-12-07
import android.text.format.DateUtils;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;

import androidx.core.view.MenuProvider;
import androidx.lifecycle.Lifecycle;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.database.ValueEventListener;

import ca.kava.it.sentryrack.controller.ActivityHistoryFilter;
import ca.kava.it.sentryrack.model.ActivityClearRepository;

public class ActivityFragment extends Fragment implements LogController.Callback {

    // Live activity history - @author Anvesh Rachakonda @date 2026-12-06
    private LogController logController;
    private ActivityListAdapter adapter;
    private TextView totalCount;
    private TextView emptyText;
    private List<LogEntry> latest = new ArrayList<>();
    private LogController.ActivityFilter filter = LogController.ActivityFilter.ALL;

    // Time range chips and "Clear my activity" - @author Krushna Patel @date 2026-12-07
    private static final String STATE_RANGE = "activity_time_range";
    private static final String STATE_SHOW_CLEARED = "activity_show_cleared";
    private ActivityHistoryFilter.TimeRange timeRange = ActivityHistoryFilter.TimeRange.LAST_7_DAYS;
    private long clearedAt;               // users/{uid}/activityClearedAt, 0 = never cleared
    private boolean showCleared;          // "Show cleared events" was tapped
    private String clearUid;
    private ValueEventListener clearedAtListener;
    private ChipGroup rangeChips;
    private MaterialButton showOlderButton;
    private View clearedState;
    private TextView clearedMessage;

    public ActivityFragment() {
        // Required empty public constructor
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        View view = inflater.inflate(R.layout.activity_fragment, container, false);

        return view;
    }

    /** Connects the list and the filter spinner to the live log.
     * @author Anvesh Rachakonda
     * @date 2026-12-06
     */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        totalCount = view.findViewById(R.id.activityTotalCount);
        emptyText = view.findViewById(R.id.activityEmptyText);

        UserData user = new AuthController().getCurrentUser();
        String uid = user == null ? null : user.getUid();

        RecyclerView list = view.findViewById(R.id.activityRecyclerView);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ActivityListAdapter(uid);
        list.setAdapter(adapter);

        // Filter: All / Rack created / Rack deleted / Rack edited / Alert resolved (same order as ActivityFilter)
        Spinner spinner = view.findViewById(R.id.activityFilterSpinner);
        ArrayAdapter<CharSequence> choices = ArrayAdapter.createFromResource(requireContext(),
                R.array.activity_filters, android.R.layout.simple_spinner_item);
        choices.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(choices);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int position, long id) {
                filter = LogController.ActivityFilter.values()[position];
                showActivity();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        setUpTimeRangeAndClear(view, uid, savedInstanceState);   // Krushna Patel 2026-12-07

        showActivity();   // shows 0 until Firebase answers
        logController = new LogController(this);
        logController.start(uid);
    }

    @Override
    public void onDestroyView() {
        if (logController != null) logController.stop();
        ActivityClearRepository.stop(clearUid, clearedAtListener);   // Krushna Patel 2026-12-07
        clearedAtListener = null;
        super.onDestroyView();
    }

    // LogController.Callback - every change in Firebase arrives here
    @Override
    public void onLogsChanged(List<LogEntry> entries) {
        if (!isAdded()) return;
        latest = entries;
        showActivity();
    }

    @Override
    public void onError(String message) {
        if (!isAdded()) return;
        Toast.makeText(requireContext(), getString(R.string.activity_load_error, message),
                Toast.LENGTH_LONG).show();
    }

    // List + "N events" next to the title + empty message, for the chosen filter
    private void showActivity() {
        List<LogEntry> shown = LogController.activity(latest, filter);
        // Time range and the user's cleared time - Krushna Patel 2026-12-07
        shown = ActivityHistoryFilter.apply(shown, timeRange, clearedAt, showCleared, System.currentTimeMillis());
        int count = shown.size();
        adapter.submitList(shown);
        totalCount.setText(getResources().getQuantityString(R.plurals.activity_count, count, count));
        emptyText.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
        showClearedState(count);   // Krushna Patel 2026-12-07
    }

    //--- TIME RANGE + CLEAR MY ACTIVITY ---

    /** Chips, "Show older activity", the overflow item and the cleared state.
     * Clearing only saves users/{uid}/activityClearedAt: nothing is deleted.
     * @author Krushna Patel
     * @date 2026-12-07
     */
    private void setUpTimeRangeAndClear(View view, String uid, @Nullable Bundle savedInstanceState) {
        clearUid = uid;
        if (savedInstanceState != null) {   // keep the chosen chip after a rotation
            timeRange = ActivityHistoryFilter.TimeRange.valueOf(savedInstanceState.getString(
                    STATE_RANGE, ActivityHistoryFilter.TimeRange.LAST_7_DAYS.name()));
            showCleared = savedInstanceState.getBoolean(STATE_SHOW_CLEARED, false);
        }

        rangeChips = view.findViewById(R.id.activityRangeChips);
        showOlderButton = view.findViewById(R.id.activityShowOlderButton);
        clearedState = view.findViewById(R.id.activityClearedState);
        clearedMessage = view.findViewById(R.id.activityClearedMessage);

        rangeChips.check(chipIdFor(timeRange));
        rangeChips.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            timeRange = rangeFor(checkedIds.get(0));
            showActivity();
        });
        // 7 days -> 30 days -> All time (the chip listener refreshes the list)
        showOlderButton.setOnClickListener(v -> rangeChips.check(chipIdFor(timeRange.older())));

        view.findViewById(R.id.activityShowClearedButton).setOnClickListener(v -> {
            showCleared = true;
            showActivity();
        });

        // "Clear my activity" in the toolbar overflow, only while this screen is open
        requireActivity().addMenuProvider(new MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
                inflater.inflate(R.menu.activity_menu, menu);
            }

            @Override
            public boolean onMenuItemSelected(@NonNull MenuItem item) {
                if (item.getItemId() == R.id.action_clear_activity) {
                    confirmClear();
                    return true;
                }
                return false;
            }
        }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);

        if (uid != null) {
            clearedAtListener = ActivityClearRepository.listen(uid, value -> {
                clearedAt = value;
                if (isAdded() && getView() != null) showActivity();
            });
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_RANGE, timeRange.name());
        outState.putBoolean(STATE_SHOW_CLEARED, showCleared);
    }

    // Asks first, and says plainly that teammates keep seeing everything
    private void confirmClear() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.activity_clear_title)
                .setMessage(R.string.activity_clear_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.activity_clear_confirm, (dialog, which) -> clearActivity())
                .show();
    }

    private void clearActivity() {
        if (clearUid == null) return;
        long previous = clearedAt;   // for Undo
        showCleared = false;
        ActivityClearRepository.clearNow(clearUid, (success, error) -> {
            if (!isAdded() || getView() == null) return;
            if (!success) {
                Utility.showLongToast(requireContext(), getString(R.string.activity_clear_error, error));
                return;
            }
            Snackbar snackbar = Snackbar.make(requireView(), R.string.activity_cleared, Snackbar.LENGTH_LONG)
                    .setAction(R.string.activity_undo, v ->
                            ActivityClearRepository.restore(clearUid, previous, (undone, undoError) -> {
                                if (!undone && isAdded()) {
                                    Utility.showLongToast(requireContext(),
                                            getString(R.string.activity_clear_error, undoError));
                                }
                            }));
            View bottomNav = requireActivity().findViewById(R.id.bottomNavigation);
            if (bottomNav != null) snackbar.setAnchorView(bottomNav);   // above the bottom bar
            snackbar.show();
        });
    }

    // "You're all caught up" instead of the plain empty text when the list is empty because of Clear
    private void showClearedState(int count) {
        if (clearedState == null) return;   // not set up yet
        boolean cleared = ActivityHistoryFilter.emptyBecauseCleared(count, clearedAt, showCleared);
        clearedState.setVisibility(cleared ? View.VISIBLE : View.GONE);
        if (cleared) {
            emptyText.setVisibility(View.GONE);
            String when = DateUtils.formatDateTime(requireContext(), clearedAt,
                    DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME);
            clearedMessage.setText(getString(R.string.activity_cleared_message, when));
        }
        showOlderButton.setVisibility(!cleared && timeRange != ActivityHistoryFilter.TimeRange.ALL_TIME
                ? View.VISIBLE : View.GONE);
    }

    private static int chipIdFor(ActivityHistoryFilter.TimeRange range) {
        if (range == ActivityHistoryFilter.TimeRange.LAST_30_DAYS) return R.id.activityRange30;
        if (range == ActivityHistoryFilter.TimeRange.ALL_TIME) return R.id.activityRangeAll;
        return R.id.activityRange7;
    }

    private static ActivityHistoryFilter.TimeRange rangeFor(int chipId) {
        if (chipId == R.id.activityRange30) return ActivityHistoryFilter.TimeRange.LAST_30_DAYS;
        if (chipId == R.id.activityRangeAll) return ActivityHistoryFilter.TimeRange.ALL_TIME;
        return ActivityHistoryFilter.TimeRange.LAST_7_DAYS;
    }
}
