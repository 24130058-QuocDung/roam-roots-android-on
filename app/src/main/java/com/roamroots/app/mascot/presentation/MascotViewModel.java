package com.roamroots.app.mascot.presentation;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.roamroots.app.mascot.domain.GetMascotDialogueUseCase;
import com.roamroots.app.mascot.domain.MascotDialogue;
import com.roamroots.app.mascot.domain.MascotAnimationType;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

@HiltViewModel
public class MascotViewModel extends ViewModel {
    private final GetMascotDialogueUseCase useCase;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final MutableLiveData<MascotUIState> uiState = new MutableLiveData<>(
            new MascotUIState("Meo meo! Chào bạn, Méo đây nè!", MascotAnimationType.WAVE, false));

    @Inject
    public MascotViewModel(GetMascotDialogueUseCase useCase) {
        this.useCase = useCase;
    }

    public LiveData<MascotUIState> getUiState() { return uiState; }

    /** Xử lý sự kiện ở luồng nền vì repository có truy vấn Room. */
    public void handleEvent(String event) {
        io.execute(() -> {
            try {
                MascotDialogue dialogue = useCase.execute(event);
                uiState.postValue(new MascotUIState(dialogue.getText(), dialogue.getAnimationType(),
                        true));
            } catch (Exception e) {
                uiState.postValue(new MascotUIState("Méo chưa tải được lời thoại. Bạn thử lại nha!",
                        MascotAnimationType.ERROR, false));
            }
        });
    }

    public void onSpeechCompleted() {
        MascotUIState old = uiState.getValue();
        if (old != null) uiState.setValue(new MascotUIState(old.getDialogueText(),
                old.getAnimType() == MascotAnimationType.TALKING ? MascotAnimationType.IDLE : old.getAnimType(), false));
    }

    @Override protected void onCleared() {
        io.shutdownNow();
        super.onCleared();
    }
}
