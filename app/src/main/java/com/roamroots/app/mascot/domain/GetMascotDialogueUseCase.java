package com.roamroots.app.mascot.domain;

import javax.inject.Inject;

/** Use case độc lập với Android UI. */
public class GetMascotDialogueUseCase {
    private final BangAnhXaLoiThoai mapper;
    private final MascotDialogueRepository repository;

    @Inject
    public GetMascotDialogueUseCase(BangAnhXaLoiThoai mapper, MascotDialogueRepository repository) {
        this.mapper = mapper;
        this.repository = repository;
    }

    public MascotDialogue execute(String event) {
        return mapper.map(event, repository.getContextData(event));
    }
}
