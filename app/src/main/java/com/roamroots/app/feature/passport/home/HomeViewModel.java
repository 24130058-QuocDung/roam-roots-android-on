package com.roamroots.app.feature.passport.home;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.roamroots.app.core.util.LiveDataMap;
import com.roamroots.app.feature.passport.domain.PassportRepository;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/** Chỉ phục vụ dấu chấm than: chỉ đếm số con dấu chưa xem, không đọc cả danh sách. */
@HiltViewModel
public class HomeViewModel extends ViewModel {
    private final LiveData<HomeUiState> homeUiState;

    @Inject
    public HomeViewModel(PassportRepository repository) {
        this.homeUiState = LiveDataMap.map(repository.observeUnrevealedCount(),
                count -> toState(count));
    }

    public LiveData<HomeUiState> getHomeUiState() {
        return homeUiState;
    }

    static HomeUiState toState(Integer count) {
        return new HomeUiState(count != null && count > 0);
    }
}
