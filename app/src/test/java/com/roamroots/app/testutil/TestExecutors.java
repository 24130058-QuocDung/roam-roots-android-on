package com.roamroots.app.testutil;

import com.roamroots.app.core.AppExecutors;

import java.util.ArrayDeque;
import java.util.Queue;

/** AppExecutors cho test: cả luồng nền và luồng chính đều do test điều khiển. */
public class TestExecutors {
    public final ManualExecutorService io = new ManualExecutorService();
    private final Queue<Runnable> main = new ArrayDeque<>();
    public final AppExecutors executors = new AppExecutors(io, new java.util.concurrent.Executor() {
        @Override
        public void execute(Runnable r) {
            main.add(r);
        }
    });

    public int pendingMain() {
        return main.size();
    }

    public void flushMain() {
        Runnable r;
        while ((r = main.poll()) != null) {
            r.run();
        }
    }
}
