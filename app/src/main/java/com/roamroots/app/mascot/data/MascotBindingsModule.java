package com.roamroots.app.mascot.data;

import android.content.Context;

import com.roamroots.app.db.AppDatabase;
import com.roamroots.app.mascot.domain.MascotDialogueRepository;
import com.roamroots.app.mascot.infrastructure.MascotSpeechService;

import javax.inject.Singleton;

import dagger.Binds;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;

@Module
@InstallIn(SingletonComponent.class)
public abstract class MascotBindingsModule {
    @Binds
    public abstract MascotDialogueRepository bindMascotDialogueRepository(MascotDialogueRepositoryImpl impl);

    @Provides
    public static MascotDialogueDao provideMascotDialogueDao(AppDatabase database) {
        return database.mascotDialogueDao();
    }

    @Provides
    @Singleton
    public static MascotSpeechService provideMascotSpeechService(@ApplicationContext Context context) {
        return MascotSpeechService.getOrCreate(context);
    }
}
