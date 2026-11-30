package com.mahennig.async.demos;

import com.mahennig.async.ConcurrencyStyle;
import com.mahennig.async.Probe;
import com.mahennig.async.Styles;
import com.mahennig.async.Workloads;

import java.time.Duration;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * One task fails early. What happens to all the others?
 * This is where the styles differ most.
 */
public final class FailureDemo {

    private static final int TASKS = 40;
    private static final Duration FAIL_AFTER = Duration.ofMillis(50);
    private static final Duration WORK = Duration.ofMillis(300);

    private FailureDemo() {
    }

    public static void run() {
        System.out.printf("%d tasks of %d ms; task 0 fails after %d ms%n%n",
                TASKS, WORK.toMillis(), FAIL_AFTER.toMillis());
        System.out.printf("%-20s %12s %8s %10s %14s%n",
                "style", "caller sees", "started", "succeeded", "still running");

        List<Integer> inputs = IntStream.range(0, TASKS).boxed().toList();
        Function<Integer, Integer> task = i -> {
            if (i == 0) {
                Workloads.sleep(FAIL_AFTER);
                throw new IllegalStateException("task 0 failed");
            }
            return Workloads.fetch(i, WORK);
        };

        for (ConcurrencyStyle style : Styles.all()) {
            Probe probe = new Probe();
            long start = System.nanoTime();
            try {
                style.map(inputs, probe.observe(task));
                throw new AssertionError(style.name() + " swallowed the failure");
            } catch (RuntimeException expected) {
                long millis = (System.nanoTime() - start) / 1_000_000;
                int stillRunning = probe.running(); // sampled as the caller regains control
                settle(probe);                      // let stragglers finish before counting
                System.out.printf("%-20s %9d ms %8d %10d %14d%n",
                        style.name(), millis, probe.started(), probe.succeeded(), stillRunning);
            }
        }

        System.out.println("""

                caller sees   : time until the exception reached the caller
                succeeded     : tasks that ran to completion although the result was already lost
                still running : tasks the caller left behind (leaked work)""");
    }

    /** Waits until no task has been running for a while, including ones that were still queued. */
    private static void settle(Probe probe) {
        int started;
        do {
            started = probe.started();
            Workloads.sleep(WORK.multipliedBy(2));
        } while (probe.running() > 0 || probe.started() != started);
    }
}
