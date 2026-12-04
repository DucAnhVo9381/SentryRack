// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.controller;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import ca.kava.it.sentryrack.model.RackStatus;

// Shared by the toolbar search (MainActivity), the Racks screen and, later, the Dashboard
// status blocks. Scoped to the activity so the search text and filter survive screen changes.
public class RackFilterController extends ViewModel {

    public enum StatusFilter { ALL, HEALTHY, WARNING, CRITICAL }

    private final MutableLiveData<String> query = new MutableLiveData<>("");
    private final MutableLiveData<StatusFilter> statusFilter = new MutableLiveData<>(StatusFilter.ALL);

    public LiveData<String> getQuery() {
        return query;
    }

    public LiveData<StatusFilter> getStatusFilter() {
        return statusFilter;
    }

    public String currentQuery() {
        String value = query.getValue();
        return value == null ? "" : value;
    }

    public StatusFilter currentStatusFilter() {
        StatusFilter value = statusFilter.getValue();
        return value == null ? StatusFilter.ALL : value;
    }

    public void setQuery(String text) {
        String value = text == null ? "" : text.trim();
        if (!value.equals(currentQuery())) {
            query.setValue(value);
        }
    }

    public void setStatusFilter(StatusFilter filter) {
        StatusFilter value = filter == null ? StatusFilter.ALL : filter;
        if (value != currentStatusFilter()) {
            statusFilter.setValue(value);
        }
    }

    // Keeps racks whose name contains the search text and whose condition matches the filter
    public static List<RackStatus> apply(List<RackStatus> racks, String query,
                                         StatusFilter filter, long staleMs) {
        List<RackStatus> result = new ArrayList<>();
        if (racks == null) {
            return result;
        }
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (RackStatus rack : racks) {
            String name = rack.name == null ? "" : rack.name.toLowerCase(Locale.ROOT);
            if (!name.contains(needle)) {
                continue;
            }
            if (!matches(rack.getCondition(staleMs), filter)) {
                continue;
            }
            result.add(rack);
        }
        return result;
    }

    private static boolean matches(RackStatus.Condition condition, StatusFilter filter) {
        if (filter == null || filter == StatusFilter.ALL) {
            return true;
        }
        switch (filter) {
            case HEALTHY:
                return condition == RackStatus.Condition.HEALTHY;
            case WARNING:
                return condition == RackStatus.Condition.WARNING;
            case CRITICAL:
                return condition == RackStatus.Condition.CRITICAL;
            default:
                return true;
        }
    }
}
