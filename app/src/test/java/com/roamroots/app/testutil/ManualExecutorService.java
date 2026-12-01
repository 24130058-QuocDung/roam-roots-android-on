package com.roamroots.app.testutil;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;

/** Executor chạy THỦ CÔNG: việc được xếp hàng, test tự quyết định lúc nào chạy. Để kiểm thử đua luồng và hủy. */
public class ManualExecutorService extends AbstractExecutorService {
    private final Queue<Runnable> queue = new ArrayDeque<>();

    @Override
    public void execute(Runnable command) {
        queue.add(command);
    }

    public int pending() {
        return queue.size();
    }

    /** Chạy một việc đang chờ; trả false nếu hàng đợi rỗng. */
    public boolean runNext() {
        Runnable r = queue.poll();
        if (r == null) {
            return false;
        }
        r.run();
        return true;
    }

    public void runAll() {
        while (runNext()) { }
    }

    @Override public void shutdown() { }
    @Override public List<Runnable> shutdownNow() { return Collections.emptyList(); }
    @Override public boolean isShutdown() { return false; }
    @Override public boolean isTerminated() { return false; }
    @Override public boolean awaitTermination(long t, TimeUnit u) { return true; }
}
