// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.view;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.controller.AuthController;
import ca.kava.it.sentryrack.controller.DashboardRackController;
import ca.kava.it.sentryrack.controller.RackListAdapter;
import ca.kava.it.sentryrack.controller.RackFilterController;
import ca.kava.it.sentryrack.model.RackRepository;
import ca.kava.it.sentryrack.model.RackStatus;
import ca.kava.it.sentryrack.model.UserData;

public class RacksFragment extends Fragment implements DashboardRackController.Callback {

    private static final long STALE_CHECK_INTERVAL_MS = 20_000; // 20 seconds

    private final RackRepository rackRepository = new RackRepository();
    private RackListAdapter adapter;
    private DashboardRackController controller;
    private RackFilterController filterController;

    // Every rack of the user. The adapter only gets the ones that pass search + filter.
    private List<RackStatus> allRacks = Collections.emptyList();

    private ChipGroup chipGroup;
    private TextView emptyText;
    private TextView countText;

    // RackData data = dead RackData = OFFLINE
    private final Handler staleHandler = new Handler(Looper.getMainLooper());
    private final Runnable staleRunnable = new Runnable() {
        @Override
        public void run() {
            if (adapter != null) {
                applyFilters();
                if (adapter.getItemCount() > 0) {
                    adapter.notifyItemRangeChanged(0, adapter.getItemCount());
                }
            }
            staleHandler.postDelayed(this, STALE_CHECK_INTERVAL_MS);
        }
    };

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.racks_fragment, container, false);

        filterController = new ViewModelProvider(requireActivity()).get(RackFilterController.class);

        RecyclerView recyclerView = view.findViewById(R.id.racksRecyclerView);
        chipGroup = view.findViewById(R.id.racksFilterChipGroup);
        emptyText = view.findViewById(R.id.racksEmptyText);
        countText = view.findViewById(R.id.racksCount);

        adapter = new RackListAdapter();
        adapter.setOnItemClickListener(rack -> openRackDetail(rack));      // tap = sensor details
        adapter.setOnItemLongClickListener(rack -> showDeleteDialog(rack)); // long press = delete

        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);

        controller = new DashboardRackController(this);

        view.findViewById(R.id.racksRegisterButton).setOnClickListener(v ->
                requireActivity().getSupportFragmentManager()
                        .beginTransaction()
                        .replace(R.id.fragment_container, new RegisterRackFragment())
                        .addToBackStack(null)
                        .commit());

        // Show the saved filter first, then listen for chip taps
        chipGroup.check(chipIdFor(filterController.currentStatusFilter()));
        chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                filterController.setStatusFilter(filterFor(checkedIds.get(0)));
            }
        });

        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Toolbar search text and status filter (also set by the Dashboard status blocks)
        filterController.getQuery().observe(getViewLifecycleOwner(), query -> applyFilters());
        filterController.getStatusFilter().observe(getViewLifecycleOwner(), filter -> {
            int chipId = chipIdFor(filter);
            if (chipGroup.getCheckedChipId() != chipId) {
                chipGroup.check(chipId);
            }
            applyFilters();
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        UserData currentUserData = new AuthController().getCurrentUser();
        if (currentUserData == null) {
            allRacks = Collections.emptyList();
            applyFilters();
            return;
        }
        controller.start(currentUserData.getUid());
        staleHandler.postDelayed(staleRunnable, STALE_CHECK_INTERVAL_MS);
    }

    @Override
    public void onStop() {
        super.onStop();
        if (controller != null) controller.stop();
        staleHandler.removeCallbacks(staleRunnable);
    }

    @Override
    public void onRacksChanged(List<RackStatus> racks) {
        if (adapter == null) return;
        allRacks = new ArrayList<>(racks);
        applyFilters();
    }

    @Override
    public void onError(String message) {
        if (getContext() != null) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
        }
    }

    // Search text + status chip decide which racks are shown
    private void applyFilters() {
        if (adapter == null || !isAdded()) return;

        List<RackStatus> filtered = RackFilterController.apply(
                allRacks,
                filterController.currentQuery(),
                filterController.currentStatusFilter(),
                RackStatus.STALE_AFTER_MS);
        adapter.submitList(filtered);

        countText.setText(getResources().getQuantityString(
                R.plurals.racks_total_count, filtered.size(), filtered.size()));

        if (filtered.isEmpty()) {
            emptyText.setText(allRacks.isEmpty()
                    ? R.string.racks_empty_none
                    : R.string.racks_empty_filtered);
            emptyText.setVisibility(View.VISIBLE);
        } else {
            emptyText.setVisibility(View.GONE);
        }
    }

    private int chipIdFor(RackFilterController.StatusFilter filter) {
        switch (filter) {
            case HEALTHY:
                return R.id.racksChipHealthy;
            case WARNING:
                return R.id.racksChipWarning;
            case CRITICAL:
                return R.id.racksChipCritical;
            default:
                return R.id.racksChipAll;
        }
    }

    private RackFilterController.StatusFilter filterFor(int chipId) {
        if (chipId == R.id.racksChipHealthy) return RackFilterController.StatusFilter.HEALTHY;
        if (chipId == R.id.racksChipWarning) return RackFilterController.StatusFilter.WARNING;
        if (chipId == R.id.racksChipCritical) return RackFilterController.StatusFilter.CRITICAL;
        return RackFilterController.StatusFilter.ALL;
    }

    // Tap on a rack: open its sensor data screen
    private void openRackDetail(RackStatus rack) {
        requireActivity().getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, RackDetailFragment.newInstance(rack.rackId, rack.name))
                .addToBackStack(null)   // toolbar/system back returns to Racks - Anvesh Rachakonda 2026-12-06
                .commit();
    }

    // Show delete dialog for long click listener
    private void showDeleteDialog(RackStatus rack) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.racks_delete_title)
                .setMessage(getString(R.string.racks_delete_message, rack.name))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.racks_delete_confirm, (dialog, which) -> {
                    UserData user = new AuthController().getCurrentUser();
                    if (user == null) return;
                    rackRepository.deleteRack(rack.rackId, user.getUid(), new RackRepository.DeleteRackCallback() {
                        @Override
                        public void onSuccess() {
                            if (getContext() != null) {
                                Toast.makeText(requireContext(),
                                        getString(R.string.racks_deleted, rack.name),
                                        Toast.LENGTH_LONG).show();
                            }
                        }

                        @Override
                        public void onError(String message) {
                            if (getContext() != null) {
                                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                            }
                        }
                    });
                })
                .show();
    }
}
