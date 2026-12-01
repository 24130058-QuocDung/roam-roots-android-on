package com.roamroots.app.core.location;

import androidx.lifecycle.LiveData;

import com.roamroots.app.core.model.LocationSample;

public interface LocationRepository {
    /**
     * Luồng mẫu vị trí. GPS chỉ bật khi có observer đầu tiên và tắt khi observer cuối bị gỡ.
     */
    LiveData<LocationSample> observeLocation();
}
