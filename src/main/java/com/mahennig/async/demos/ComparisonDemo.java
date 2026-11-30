package com.mahennig.async.demos;

import com.mahennig.async.ConcurrencyStyle;
import com.mahennig.async.Probe;
import com.mahennig.async.Styles;
import com.mahennig.async.Workloads;

import java.time.Duration;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;

/** Runs every style against the same I/O-bound and CPU-bound workload. */
public final class ComparisonDemo {

    private static final int IO_TASKS = 200;
    private static final Duration IO_LATENCY = Duration.ofMillis(25);

    private static final int CPU_TASKS = 64;
    private static final int CPU_RANGE = 20_000;

    private ComparisonDemo() {
    }

    public static void run() {
        System.out.println("CPU cores: " + Runtime.getRuntime().availableProcessors());

        compare("I/O-bound: %d calls of %d ms each".formatted(IO_TASKS, IO_LATENCY.toMillis()),
                IntStream.range(0, IO_TASKS).boxed().toList(),
                i -> Workloads.fetch(i, IO_LATENCY));

        List<Integer> ranges = IntStream.range(0, CPU_TASKS)
                .mapToObj(i -> 10_000_000 + i * CPU_RANGE)
                .toList();
        Function<Integer, Long> primes = from -> Workloads.countPrimes(from, CPU_RANGE);
        ranges.forEach(primes::apply); // warm up the JIT so the first style is not penalised

        compare("CPU-bound: count primes in %d ranges".formatted(CPU_TASKS), ranges, primes);
    }

    private static <T, R> void compare(String title, List<T> inputs, Function<T, R> task) {
        System.out.printf("%n%s%n", title);
        System.out.printf("%-20s %9s %8s %8s %6s  %s%n", "style", "time", "speedup", "threads", "peak", "kind");

        List<R> expected = null;
        double baseline = 0;
        for (ConcurrencyStyle style : Styles.all()) {
            style.map(inputs.subList(0, 2), task); // untimed: load classes and start schedulers

            Probe probe = new Probe();
            long start = System.nanoTime();
            List<R> results = style.map(inputs, probe.observe(task));
            double millis = (System.nanoTime() - start) / 1_000_000.0;

            if (expected == null) { // the first style is sequential: our reference
                expected = results;
                baseline = millis;
            } else if (!expected.equals(results)) {
                throw new IllegalStateException(style.name() + " returned wrong results");
            }
            System.out.printf("%-20s %6.0f ms %7.1fx %8d %6d  %s%n", style.name(), millis,
                    baseline / millis, probe.threads(), probe.peak(), probe.threadKind());
        }
    }
}
