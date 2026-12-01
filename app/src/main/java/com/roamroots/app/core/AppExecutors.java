package com.roamroots.app.core;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;


/**
 * Luồng nền và luồng chính dùng chung cho cả app (Room, mạng, nén ảnh... đều chạy ở {@link #io()}).
 *
 * <p>Nhận executor qua constructor để unit test có thể truyền executor chạy đồng bộ.</p>
 */
public class AppExecutors {
    private final ExecutorService io;
    private final Executor mainThread;

    public AppExecutors(ExecutorService io, Executor mainThread) {
        this.io = io;
        this.mainThread = mainThread;
    }

    /** Bản dùng thật: 4 luồng nền, và đẩy về luồng chính bằng Handler (bài Thread/Handler). */
    public static AppExecutors create() {
        final Handler handler = new Handler(Looper.getMainLooper());
        return new AppExecutors(Executors.newFixedThreadPool(4), handler::post);
    }

    /** Executor luồng nền. Dùng submit() để có Future và hủy được. */
    public ExecutorService io() {
        return io;
    }

    /** Chạy một việc trên luồng chính. */
    public void postToMain(Runnable r) {
        mainThread.execute(r);
    }
}
