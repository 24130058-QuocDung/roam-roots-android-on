package com.roamroots.app.feature.passport.di;

import com.roamroots.app.feature.passport.data.PassportRepositoryImpl;
import com.roamroots.app.feature.passport.domain.PassportRepository;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

@Module
@InstallIn(SingletonComponent.class)
public abstract class PassportModule {
    @Binds
    abstract PassportRepository bindPassportRepository(PassportRepositoryImpl impl);
}
