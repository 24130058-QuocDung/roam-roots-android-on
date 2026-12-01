package com.roamroots.app.core.util;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

/**
 * Đổi kiểu của một LiveData. Dùng MediatorLiveData (API ổn định) thay cho Transformations.map
 * để không phụ thuộc vào thay đổi chữ ký của Transformations giữa các phiên bản lifecycle.
 */
public final class LiveDataMap {
    private LiveDataMap() {}

    public interface Mapper<I, O> {
        O apply(I input);
    }

    public static <I, O> LiveData<O> map(LiveData<I> source, final Mapper<I, O> mapper) {
        final MediatorLiveData<O> result = new MediatorLiveData<>();
        result.addSource(source, value -> result.setValue(mapper.apply(value)));
        return result;
    }
}
