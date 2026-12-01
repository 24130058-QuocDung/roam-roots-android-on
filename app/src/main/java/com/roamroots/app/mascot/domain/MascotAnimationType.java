package com.roamroots.app.mascot.domain;

/** Trang thai hoat anh cua Be Meo, doi chieu bo sprite trong kich ban. */
public enum MascotAnimationType {
    IDLE, WAVE, HAPPY, SLEEP, WAKE, TALKING, DRINK_TEA, WALKING, BOX, STAMP,
    COMFORT, ERROR, DRAG, RELEASE,
    /** Bo 0: meo mat truoc + duoi quay nhe (dung cho tab Lich trinh, trang thai du phong). */
    FRONT,
    /** Bo 0: meo quay lung (canh mo man). */
    BACK
}