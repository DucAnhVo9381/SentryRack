// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.controller;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.util.Objects;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.model.LogEntry;
import ca.kava.it.sentryrack.view.RackIssueText;

/**
 * Cards of the Activity screen (activity_rv_item.xml):
 * rack created (green), rack deleted (grey) and alert resolved (blue).
 * Shows who did it ("by you" / "by a teammate") and when ("2 hours ago").
 * @author Anvesh Rachakonda
 * @date 2026-12-06
 */
public class ActivityListAdapter extends ListAdapter<LogEntry, ActivityListAdapter.VH> {

    private final String currentUid;

    public ActivityListAdapter(String currentUid) {
        super(new DiffUtil.ItemCallback<LogEntry>() {
            @Override
            public boolean areItemsTheSame(@NonNull LogEntry oldItem, @NonNull LogEntry newItem) {
                return oldItem.id.equals(newItem.id);
            }

            @Override
            public boolean areContentsTheSame(@NonNull LogEntry oldItem, @NonNull LogEntry newItem) {
                return oldItem.status == newItem.status
                        && oldItem.activityTime() == newItem.activityTime()
                        && Objects.equals(oldItem.rackName, newItem.rackName);
            }
        });
        this.currentUid = currentUid;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.activity_rv_item, parent, false);
        return new VH(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        LogEntry entry = getItem(position);
        Context context = holder.itemView.getContext();

        int iconRes;
        int colorRes;
        String who;
        if (entry.type == LogEntry.Type.RACK_CREATED) {
            holder.title.setText(R.string.activity_type_created);
            iconRes = android.R.drawable.ic_input_add;
            colorRes = R.color.status_healthy;
            who = entry.userId;
        } else if (entry.type == LogEntry.Type.RACK_DELETED) {
            holder.title.setText(R.string.activity_type_deleted);
            iconRes = android.R.drawable.ic_menu_delete;
            colorRes = R.color.status_offline;
            who = entry.userId;
        } else if (entry.type == LogEntry.Type.RACK_EDITED) {
            // Rack renamed or moved - Anvesh Rachakonda 2026-12-07
            holder.title.setText(R.string.activity_type_edited);
            iconRes = android.R.drawable.ic_menu_edit;
            colorRes = R.color.status_warning;
            who = entry.userId;
        } else {   // resolved alert
            holder.title.setText(context.getString(R.string.activity_type_resolved,
                    context.getString(RackIssueText.messageRes(entry.issue))));
            iconRes = android.R.drawable.ic_menu_info_details;
            colorRes = R.color.colorPrimary;
            who = entry.resolvedBy;
        }

        boolean byMe = who != null && who.equals(currentUid);
        holder.description.setText(context.getString(
                byMe ? R.string.activity_by_you : R.string.activity_by_teammate, entry.rackName));
        holder.time.setText(DateUtils.getRelativeTimeSpanString(entry.activityTime(),
                System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS));
        holder.icon.setImageResource(iconRes);
        holder.icon.setBackgroundTintList(
                ColorStateList.valueOf(ContextCompat.getColor(context, colorRes)));
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView title, description, time;

        VH(@NonNull View view) {
            super(view);
            icon = view.findViewById(R.id.activityIcon);
            title = view.findViewById(R.id.activityTitle);
            description = view.findViewById(R.id.activityDescription);
            time = view.findViewById(R.id.activityTime);
        }
    }
}
