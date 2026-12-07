// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack.view;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.tabs.TabLayout;

import java.util.ArrayList;
import java.util.List;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.controller.AlertListAdapter;
import ca.kava.it.sentryrack.controller.AuthController;
import ca.kava.it.sentryrack.controller.LogController;
import ca.kava.it.sentryrack.model.LogEntry;
import ca.kava.it.sentryrack.model.UserData;

/** Alerts screen - opened from the bottom navigation
 * @author Krushna
 * @date 2026-09-28
 */
public class AlertsFragment extends Fragment
        implements LogController.Callback, AlertListAdapter.Listener {

    // Live active alerts - @author Anvesh Rachakonda @date 2026-12-06
    private LogController logController;
    private AlertListAdapter adapter;
    private TabLayout tabs;
    private TextView totalCount;
    private TextView emptyText;
    private String uid;

    // Loads the layout for the Alerts screen
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.alerts_fragment, container, false);
    }

    /** Connects the list to the live log of the user's locations.
     * @author Anvesh Rachakonda
     * @date 2026-12-06
     */
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        tabs = view.findViewById(R.id.alertsTabLayout);
        totalCount = view.findViewById(R.id.alertsTotalCount);
        emptyText = view.findViewById(R.id.alertsEmptyText);

        RecyclerView list = view.findViewById(R.id.alertsRecyclerView);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new AlertListAdapter(this);
        list.setAdapter(adapter);

        showAlerts(new ArrayList<>());   // shows 0 until Firebase answers

        UserData user = new AuthController().getCurrentUser();
        uid = user == null ? null : user.getUid();
        logController = new LogController(this);
        logController.start(uid);
    }

    @Override
    public void onDestroyView() {
        if (logController != null) logController.stop();
        super.onDestroyView();
    }

    // LogController.Callback - every change in Firebase arrives here
    @Override
    public void onLogsChanged(List<LogEntry> entries) {
        if (!isAdded()) return;
        showAlerts(LogController.activeAlerts(entries));
    }

    @Override
    public void onError(String message) {
        if (!isAdded()) return;
        Toast.makeText(requireContext(), getString(R.string.alerts_load_error, message),
                Toast.LENGTH_LONG).show();
    }

    // List + "Active (N)" tab + "N alerts" next to the title + empty message
    private void showAlerts(List<LogEntry> alerts) {
        int count = alerts.size();
        adapter.submitList(alerts);
        TabLayout.Tab tab = tabs.getTabAt(0);
        if (tab != null) tab.setText(getString(R.string.alerts_tab_active, count));
        totalCount.setText(getResources().getQuantityString(R.plurals.alerts_count, count, count));
        emptyText.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
    }

    //--- CARD BUTTONS ---

    // View rack: opens the rack's sensor screen; back returns here
    @Override
    public void onViewRack(LogEntry alert) {
        requireActivity().getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container,
                        RackDetailFragment.newInstance(alert.rackId, alert.rackName))
                .addToBackStack(null)
                .commit();
    }

    // Acknowledge: the alert is resolved in Firebase; the live list removes the card by itself
    @Override
    public void onAcknowledge(LogEntry alert) {
        logController.acknowledge(alert, uid, (success, error) -> {
            if (!isAdded()) return;
            if (success) {
                Snackbar.make(requireView(), getString(R.string.alert_acknowledged,
                        getString(RackIssueText.messageRes(alert.issue))), Snackbar.LENGTH_SHORT).show();
            } else {
                Toast.makeText(requireContext(), getString(R.string.alert_acknowledge_failed, error),
                        Toast.LENGTH_LONG).show();
            }
        });
    }
}
