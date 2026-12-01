package com.roamroots.app.feature.passport.home;

/** Trạng thái màn hình chính liên quan đến Hộ chiếu. */
public final class HomeUiState {
    private final boolean hasUnrevealed;

    public HomeUiState(boolean hasUnrevealed) {
        this.hasUnrevealed = hasUnrevealed;
    }

    public boolean hasUnrevealed() { return hasUnrevealed; }
}
