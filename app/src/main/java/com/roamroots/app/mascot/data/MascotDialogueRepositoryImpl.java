package com.roamroots.app.mascot.data;

import com.roamroots.app.mascot.domain.MascotDialogueRepository;

import javax.inject.Inject;

/** Đọc lời thoại tùy chỉnh từ Room; nếu chưa có thì để mapper dùng lời thoại mặc định. */
public class MascotDialogueRepositoryImpl implements MascotDialogueRepository {
    private final MascotDialogueDao dao;

    @Inject
    public MascotDialogueRepositoryImpl(MascotDialogueDao dao) {
        this.dao = dao;
    }

    @Override
    public String getContextData(String event) {
        if (event == null) return "";
        String value = dao.getText(event);
        return value == null ? "" : value;
    }
}
