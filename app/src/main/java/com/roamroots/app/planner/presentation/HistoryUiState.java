package com.roamroots.app.planner.presentation;

import com.roamroots.app.planner.domain.model.ItinerarySummary;

import java.util.Collections;
import java.util.List;

/** Trạng thái màn hình Lịch sử chuyến đi. */
public final class HistoryUiState {
    public enum Status { EMPTY, SUCCESS }

    public final Status status;
    public final List<ItinerarySummary> items;

    private HistoryUiState(Status status, List<ItinerarySummary> items) {
        this.status = status;
        this.items = items;
    }

    public static HistoryUiState of(List<ItinerarySummary> items) {
        return items.isEmpty()
                ? new HistoryUiState(Status.EMPTY, Collections.<ItinerarySummary>emptyList())
                : new HistoryUiState(Status.SUCCESS, items);
    }
}
