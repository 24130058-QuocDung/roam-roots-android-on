package com.roamroots.app.core.location;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.google.android.gms.location.LocationServices;
import com.roamroots.app.core.model.LocationSample;

import javax.inject.Inject;
import javax.inject.Singleton;

import dagger.hilt.android.qualifiers.ApplicationContext;

/** Một LocationLiveData duy nhất dùng chung cho cả app (bản đồ, hộ chiếu...). */
@Singleton
public class LocationRepositoryImpl implements LocationRepository {
    private final LocationLiveData locationLiveData;

    @Inject
    public LocationRepositoryImpl(@ApplicationContext Context context) {
        this.locationLiveData = new LocationLiveData(LocationServices.getFusedLocationProviderClient(context));
    }

    @Override
    public LiveData<LocationSample> observeLocation() {
        return locationLiveData;
    }
}
