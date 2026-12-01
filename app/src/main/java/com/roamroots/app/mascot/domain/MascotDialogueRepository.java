package com.roamroots.app.mascot.domain;

/** Hợp đồng lấy ngữ cảnh/lời thoại; Domain không phụ thuộc Room. */
public interface MascotDialogueRepository {
    String getContextData(String event);
}
