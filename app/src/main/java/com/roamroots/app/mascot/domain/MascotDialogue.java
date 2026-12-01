package com.roamroots.app.mascot.domain;

/** Một câu thoại và hoạt ảnh tương ứng. */
public class MascotDialogue {
    private final String text;
    private final MascotAnimationType animationType;

    public MascotDialogue(String text, MascotAnimationType animationType) {
        this.text = text == null ? "" : text;
        this.animationType = animationType == null ? MascotAnimationType.IDLE : animationType;
    }

    public String getText() { return text; }
    public MascotAnimationType getAnimationType() { return animationType; }
}
