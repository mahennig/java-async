package com.mahennig.async;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/** Wraps a task to observe how a style actually executes it. */
public final class Probe {

    private final AtomicInteger running = new AtomicInteger();
    private final AtomicInteger peak = new AtomicInteger();
    private final AtomicInteger started = new AtomicInteger();
    private final AtomicInteger succeeded = new AtomicInteger();
    private final Set<Long> threadIds = ConcurrentHashMap.newKeySet();
    private volatile boolean sawVirtual;

    public <T, R> Function<T, R> observe(Function<T, R> task) {
        return input -> {
            Thread thread = Thread.currentThread();
            threadIds.add(thread.threadId());
            if (thread.isVirtual()) {
                sawVirtual = true;
            }
            started.incrementAndGet();
            peak.accumulateAndGet(running.incrementAndGet(), Math::max);
            try {
                R result = task.apply(input);
                succeeded.incrementAndGet();
                return result;
            } finally {
                running.decrementAndGet();
            }
        };
    }

    public int running() {
        return running.get();
    }

    public int peak() {
        return peak.get();
    }

    public int started() {
        return started.get();
    }

    public int succeeded() {
        return succeeded.get();
    }

    public int threads() {
        return threadIds.size();
    }

    public String threadKind() {
        return sawVirtual ? "virtual" : "platform";
    }
}
