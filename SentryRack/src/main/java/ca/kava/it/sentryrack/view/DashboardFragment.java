// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack.view;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.fragment.app.Fragment;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.controller.DashboardListAdapter;
import ca.kava.it.sentryrack.controller.RackFilterController;
import ca.kava.it.sentryrack.model.DashboardModel;
import ca.kava.it.sentryrack.model.UserData;
import ca.kava.it.sentryrack.controller.AuthController;
import ca.kava.it.sentryrack.controller.DashboardRackController;
import ca.kava.it.sentryrack.model.RackStatus;
import ca.kava.it.sentryrack.model.AnalyticsRepository;

public class DashboardFragment extends Fragment implements DashboardRackController.Callback {
    private DashboardRackController rackController;
    private DashboardListAdapter dashboardListAdapter;
    private List<RackStatus> currentRacks = new ArrayList<>();
    private TextView totalRackCount;
    private TextView healthyCount;
    private TextView warningCount;
    private TextView criticalCount;
    private RackFilterController filterViewModel;

    private static final long STALE_CHECK_INTERVAL_MS = 20_000;
    private final Handler staleHandler = new Handler(Looper.getMainLooper());
    private final Runnable staleRunnable = new Runnable() {
        @Override
        public void run() {
            renderRacks();
            staleHandler.postDelayed(this, STALE_CHECK_INTERVAL_MS);
        }
    };

    public DashboardFragment() {
        // Required empty public constructor
    }

    // MAIN LIFECYCLE METHOD
    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        View view = inflater.inflate(R.layout.dashboard_fragment, container, false);

        filterViewModel = new ViewModelProvider(requireActivity()).get(RackFilterController.class);

        AuthController authController = new AuthController();
        UserData currentUserData = authController.getCurrentUser();
        String displayName = (currentUserData != null && currentUserData.getDisplayName() != null) ? currentUserData.getDisplayName() : getString(R.string.user_name_default);

        TextView dashboardGreeting = view.findViewById(R.id.dashboardGreeting);
        dashboardGreeting.setText(getGreetingMessage(displayName));

        TextView viewAllAttention = view.findViewById(R.id.dashboardViewAllAttention);
        viewAllAttention.setOnClickListener(v -> {
            // Analytics: count "View all" taps
            AnalyticsRepository.log(AnalyticsRepository.EVENT_VIEW_ALL_BUTTON);
            getParentFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragment_container, new AlertsFragment())
                    .commit();
        });

        totalRackCount = view.findViewById(R.id.dashboardTotalRackCount);
        healthyCount = view.findViewById(R.id.dashboardHealthyCount);
        warningCount = view.findViewById(R.id.dashboardWarningCount);
        criticalCount = view.findViewById(R.id.dashboardCriticalCount);

        View healthyCard = view.findViewById(R.id.dashboardHealthyCard);
        View warningCard = view.findViewById(R.id.dashboardWarningCard);
        View criticalCard = view.findViewById(R.id.dashboardCriticalCard);

        RecyclerView attentionRecycler = view.findViewById(R.id.dashboardRecyclerView);
        dashboardListAdapter = new DashboardListAdapter();
        attentionRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        attentionRecycler.setAdapter(dashboardListAdapter);
        rackController = new DashboardRackController(this);

        // When user click on the card view, they will be taken to racks screen with the matching filter chip selected
        healthyCard.setOnClickListener(v -> {
            filterViewModel.setStatusFilter(RackFilterController.StatusFilter.HEALTHY);
            ((MainActivity) requireActivity()).selectBottomNavItem(R.id.racks);
        });

        warningCard.setOnClickListener(v -> {
            filterViewModel.setStatusFilter(RackFilterController.StatusFilter.WARNING);
            ((MainActivity) requireActivity()).selectBottomNavItem(R.id.racks);
        });

        criticalCard.setOnClickListener(v -> {
            filterViewModel.setStatusFilter(RackFilterController.StatusFilter.CRITICAL);
            ((MainActivity) requireActivity()).selectBottomNavItem(R.id.racks);
        });

        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        UserData currentUserData = new AuthController().getCurrentUser();
        if (currentUserData == null) {
            currentRacks.clear();
            renderRacks();
            return;
        }
        rackController.start(currentUserData.getUid());
        staleHandler.postDelayed(staleRunnable, STALE_CHECK_INTERVAL_MS);
    }

    @Override
    public void onStop() {
        super.onStop();
        if (rackController != null) rackController.stop();
        staleHandler.removeCallbacks(staleRunnable);
    }

    // Analytics: count every time the Home screen is shown (D5 #38)
    @Override
    public void onResume() {
        super.onResume();
        AnalyticsRepository.log(AnalyticsRepository.EVENT_HOME_SCREEN);
    }
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        totalRackCount = null;
        healthyCount = null;
        warningCount = null;
        criticalCount = null;
        dashboardListAdapter = null;
    }

    @Override
    public void onRacksChanged(List<RackStatus> racks) {
        currentRacks = new ArrayList<>(racks);
        renderRacks();
    }

    @Override
    public void onError(String message) {
        if (isAdded()) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
        }
    }

    // The rack's most serious problem ("Leak detected", "Rack offline, no recent readings", ...)
    // @author Anvesh Rachakonda @date 2026-12-07
    private String mainIssueText(RackStatus rack) {
        List<RackStatus.Issue> issues = rack.getIssues(RackStatus.STALE_AFTER_MS);
        return issues.isEmpty() ? "" : getString(RackIssueText.messageRes(issues.get(0)));
    }

    private void renderRacks() {
        if (!isAdded()) return;
        int healthy = 0;
        int warning = 0;
        int critical = 0;
        List<DashboardModel> dashboardModels = new ArrayList<>();

        for (RackStatus rack : currentRacks) {
            RackStatus.Condition condition = rack.getCondition(RackStatus.STALE_AFTER_MS);
            if (condition == RackStatus.Condition.CRITICAL) {
                critical++;
                dashboardModels.add(new DashboardModel(rack.name, mainIssueText(rack), rack.timestamp, true));
            } else if (condition == RackStatus.Condition.WARNING) {
                warning++;
                dashboardModels.add(new DashboardModel(rack.name, mainIssueText(rack), rack.timestamp, false));
            } else {
                healthy++;
            }
        }

        if (totalRackCount != null && isAdded()) {
            totalRackCount.setText(getResources().getQuantityString(
                    R.plurals.racks_total_count, currentRacks.size(), currentRacks.size()));
            healthyCount.setText(String.valueOf(healthy));
            warningCount.setText(String.valueOf(warning));
            criticalCount.setText(String.valueOf(critical));
            dashboardListAdapter.submitList(dashboardModels);
        }
    }

    // Greeting logic method
    private String getGreetingMessage(String userName) {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String greeting;

        if (hour < 12) {
            greeting = getString(R.string.good_morning);
        }
        else if (hour < 17) {
            greeting = getString(R.string.good_afternoon);
        }
        else {
            greeting = getString(R.string.good_evening);
        }

        return greeting + ", " + userName;
    }
}