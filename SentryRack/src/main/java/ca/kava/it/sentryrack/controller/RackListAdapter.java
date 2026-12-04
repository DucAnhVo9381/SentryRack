// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.controller;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.model.RackStatus;
import ca.kava.it.sentryrack.view.RackIssueText;

public class RackListAdapter extends ListAdapter<RackStatus, RackListAdapter.VH> {
    private static final long STALE_MS = RackStatus.STALE_AFTER_MS;

    public RackListAdapter() {
        super(new DiffUtil.ItemCallback<RackStatus>() {
            @Override
            public boolean areItemsTheSame(@NonNull RackStatus a, @NonNull RackStatus b) {
                return a.rackId.equals(b.rackId);
            }

            @Override
            public boolean areContentsTheSame(@NonNull RackStatus a, @NonNull RackStatus b) {
                return a.equals(b);
            }
        });
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.racks_rv_item, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        RackStatus r = getItem(position);
        Context context = h.itemView.getContext();

        h.racksName.setText(r.name);

        // Status chip
        RackStatus.Condition condition = r.getCondition(STALE_MS);
        boolean stale = r.isStale(STALE_MS);
        h.racksStatusChip.setText(RackIssueText.statusLabelRes(condition, stale));
        h.racksStatusChip.setBackgroundColor(
                ContextCompat.getColor(context, RackIssueText.statusColorRes(condition, stale)));

        // One-line summary. Sensor values are on the rack detail screen.
        String summary;
        List<RackStatus.Issue> issues = r.getIssues(STALE_MS);
        if (!r.hasSensorData) {
            summary = context.getString(R.string.racks_no_sensor_data);
        } else if (issues.isEmpty()) {
            summary = context.getString(R.string.racks_all_normal);
        } else {
            summary = context.getString(RackIssueText.messageRes(issues.get(0)));
            if (issues.size() > 1) {
                summary += " " + context.getString(R.string.racks_more_issues, issues.size() - 1);
            }
        }
        if (r.simulated) {
            summary += " · " + context.getString(R.string.racks_simulated_data);
        }
        h.racksLocation.setText(summary);

        // Health score
        int healthScore = r.getHealthScore(STALE_MS);
        h.racksHealthProgress.setProgress(healthScore);
        h.racksHealthValue.setText(String.valueOf(healthScore));

        h.itemView.setOnClickListener(v -> {
            if (clickListener != null) {
                clickListener.onItemClick(r);
            }
        });
        h.itemView.setOnLongClickListener(v -> {
            if (longClickListener != null) {
                longClickListener.onItemLongClick(r);
            }
            return true;
        });
    }

    public static class VH extends RecyclerView.ViewHolder {
        public final TextView racksName;
        public final TextView racksStatusChip;
        public final TextView racksLocation;
        public final ProgressBar racksHealthProgress;
        public final TextView racksHealthValue;

        public VH(@NonNull View v) {
            super(v);
            racksName = v.findViewById(R.id.racksName);
            racksStatusChip = v.findViewById(R.id.racksStatusChip);
            racksLocation = v.findViewById(R.id.racksLocation);
            racksHealthProgress = v.findViewById(R.id.racksHealthProgress);
            racksHealthValue = v.findViewById(R.id.racksHealthValue);
        }
    }

    //--- Click listeners ---
    public interface OnItemClickListener {
        void onItemClick(RackStatus rack);
    }

    public interface OnItemLongClickListener {
        void onItemLongClick(RackStatus rack);
    }

    private OnItemClickListener clickListener;
    private OnItemLongClickListener longClickListener;

    public void setOnItemClickListener(OnItemClickListener listener) {
        this.clickListener = listener;
    }

    public void setOnItemLongClickListener(OnItemLongClickListener listener) {
        this.longClickListener = listener;
    }
}
