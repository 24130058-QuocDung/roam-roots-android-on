package com.roamroots.app.core.di;

import com.roamroots.app.core.location.LocationRepository;
import com.roamroots.app.core.location.LocationRepositoryImpl;
import com.roamroots.app.core.time.SystemTimeSource;
import com.roamroots.app.core.time.TimeSource;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

@Module
@InstallIn(SingletonComponent.class)
public abstract class CoreBindingsModule {
    @Binds
    abstract TimeSource bindTimeSource(SystemTimeSource impl);

    @Binds
    abstract LocationRepository bindLocationRepository(LocationRepositoryImpl impl);
}
