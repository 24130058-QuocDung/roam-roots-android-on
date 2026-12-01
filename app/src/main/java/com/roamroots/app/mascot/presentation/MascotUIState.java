package com.roamroots.app.mascot.presentation;

import com.roamroots.app.mascot.domain.MascotAnimationType;

/** Trạng thái duy nhất mà Fragment quan sát. */
public class MascotUIState {
    private final String dialogueText;
    private final MascotAnimationType animType;
    private final boolean speaking;

    public MascotUIState(String dialogueText, MascotAnimationType animType, boolean speaking) {
        this.dialogueText = dialogueText == null ? "" : dialogueText;
        this.animType = animType == null ? MascotAnimationType.IDLE : animType;
        this.speaking = speaking;
    }
    public String getDialogueText() { return dialogueText; }
    public MascotAnimationType getAnimType() { return animType; }
    public boolean isSpeaking() { return speaking; }
}
