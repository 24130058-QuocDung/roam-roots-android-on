package com.roamroots.app.feature.passport.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.roamroots.app.core.util.LiveDataMap;
import com.roamroots.app.feature.passport.domain.BadgeCatalog;
import com.roamroots.app.feature.passport.domain.PassportRepository;

import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

@HiltViewModel
public class BadgeViewModel extends ViewModel {
    private final LiveData<List<BadgeUiModel>> badges;

    @Inject
    public BadgeViewModel(PassportRepository repository, BadgeCatalog catalog) {
        this.badges = LiveDataMap.map(repository.observeUnlockedBadges(),
                unlocked -> BadgeUiMapper.merge(catalog.all(), unlocked));
    }

    public LiveData<List<BadgeUiModel>> getBadges() {
        return badges;
    }
}
