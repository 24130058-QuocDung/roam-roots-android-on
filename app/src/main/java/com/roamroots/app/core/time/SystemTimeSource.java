package com.roamroots.app.core.time;

import android.os.SystemClock;

import javax.inject.Inject;

public class SystemTimeSource implements TimeSource {
    @Inject
    public SystemTimeSource() {}

    @Override
    public long elapsedRealtimeMillis() {
        return SystemClock.elapsedRealtime();
    }
}
