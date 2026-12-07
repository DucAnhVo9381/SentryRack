// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.controller;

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
import ca.kava.it.sentryrack.model.RackStatus;
import ca.kava.it.sentryrack.view.RackIssueText;

/**
 * Cards of the Alerts screen (alerts_rv_item.xml): one card per ACTIVE alert.
 * Title = readable problem ("Leak detected"), rack name + severity, time ("5 minutes ago"),
 * advice, and the View rack / Acknowledge buttons (handled by the screen through Listener).
 * @author Anvesh Rachakonda
 * @date 2026-12-06
 */
public class AlertListAdapter extends ListAdapter<LogEntry, AlertListAdapter.VH> {

    public interface Listener {
        void onViewRack(LogEntry alert);
        void onAcknowledge(LogEntry alert);
    }

    private final Listener listener;

    public AlertListAdapter(@NonNull Listener listener) {
        super(new DiffUtil.ItemCallback<LogEntry>() {
            @Override
            public boolean areItemsTheSame(@NonNull LogEntry oldItem, @NonNull LogEntry newItem) {
                return oldItem.id.equals(newItem.id);
            }

            @Override
            public boolean areContentsTheSame(@NonNull LogEntry oldItem, @NonNull LogEntry newItem) {
                return oldItem.status == newItem.status
                        && oldItem.timestamp == newItem.timestamp
                        && Objects.equals(oldItem.rackName, newItem.rackName);
            }
        });
        this.listener = listener;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.alerts_rv_item, parent, false);
        return new VH(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        LogEntry alert = getItem(position);
        boolean critical = alert.severity == RackStatus.Condition.CRITICAL;
        View item = holder.itemView;

        holder.title.setText(RackIssueText.messageRes(alert.issue));
        holder.rack.setText(item.getContext().getString(R.string.alert_item_rack_line,
                alert.rackName,
                item.getContext().getString(critical ? R.string.racks_status_critical
                        : R.string.racks_status_warning)));
        holder.time.setText(DateUtils.getRelativeTimeSpanString(alert.timestamp,
                System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS));
        holder.description.setText(critical ? R.string.alert_item_desc_critical
                : R.string.alert_item_desc_warning);

        // Red icon for critical, amber for warning
        holder.icon.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(
                item.getContext(), critical ? R.color.status_critical : R.color.status_warning)));

        holder.viewRack.setOnClickListener(v -> listener.onViewRack(alert));
        holder.acknowledge.setOnClickListener(v -> listener.onAcknowledge(alert));
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView title, rack, time, description;
        final View viewRack, acknowledge;

        VH(@NonNull View view) {
            super(view);
            icon = view.findViewById(R.id.alertIcon);
            title = view.findViewById(R.id.alertTitle);
            rack = view.findViewById(R.id.alertRackLocation);
            time = view.findViewById(R.id.alertTimestamp);
            description = view.findViewById(R.id.alertDescription);
            viewRack = view.findViewById(R.id.viewRackButton);
            acknowledge = view.findViewById(R.id.acknowledgeButton);
        }
    }
}
