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

public class ActivityFragment extends Fragment implements LogController.Callback {

    // Live activity history - @author Anvesh Rachakonda @date 2026-12-06
    private LogController logController;
    private ActivityListAdapter adapter;
    private TextView totalCount;
    private TextView emptyText;
    private List<LogEntry> latest = new ArrayList<>();
    private LogController.ActivityFilter filter = LogController.ActivityFilter.ALL;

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

        showActivity();   // shows 0 until Firebase answers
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
        int count = shown.size();
        adapter.submitList(shown);
        totalCount.setText(getResources().getQuantityString(R.plurals.activity_count, count, count));
        emptyText.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
    }
}
