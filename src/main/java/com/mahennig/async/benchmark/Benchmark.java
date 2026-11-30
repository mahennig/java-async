package com.mahennig.async.benchmark;

import com.mahennig.async.ConcurrencyStyle;
import com.mahennig.async.Styles;
import com.mahennig.async.Workloads;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * Measures every style several times and writes the data and charts to {@code docs/benchmark}.
 * Good enough to show orders of magnitude; it is not a replacement for JMH.
 */
public final class Benchmark {

    private static final Path OUTPUT = Path.of("docs", "benchmark");

    private static final Duration IO_LATENCY = Duration.ofMillis(25);
    private static final List<Integer> IO_SIZES = List.of(10, 100, 1_000, 10_000);
    /** Cases that cannot finish faster than this are skipped (sequential with many tasks). */
    private static final Duration SEQUENTIAL_LIMIT = Duration.ofSeconds(5);

    private static final int CPU_TASKS = 256;
    private static final int CPU_RANGE = 20_000;
    private static final int TINY_TASKS = 10_000;

    private static final int RUNS = 5;
    private static final Duration WARM_UP = Duration.ofSeconds(1);

    /** One measured case; times are in milliseconds. */
    record Result(String scenario, int tasks, String style, double median, double min, double max) {
    }

    private Benchmark() {
    }

    public static void run() throws IOException {
        List<Result> results = new ArrayList<>();

        for (int size : IO_SIZES) {
            List<Integer> inputs = IntStream.range(0, size).boxed().toList();
            boolean skipSequential = IO_LATENCY.multipliedBy(size).compareTo(SEQUENTIAL_LIMIT) > 0;
            measure(results, "io", inputs, i -> Workloads.fetch(i, IO_LATENCY), skipSequential);
        }

        List<Integer> ranges = IntStream.range(0, CPU_TASKS)
                .mapToObj(i -> 10_000_000 + i * CPU_RANGE)
                .toList();
        measure(results, "cpu", ranges, from -> Workloads.countPrimes(from, CPU_RANGE), false);

        // Next to no work per task, so what remains is the cost of the style itself.
        measure(results, "overhead", IntStream.range(0, TINY_TASKS).boxed().toList(), i -> i + 1, false);

        write(results);
    }

    private static <T, R> void measure(List<Result> results, String scenario, List<T> inputs,
                                       Function<T, R> task, boolean skipSequential) {
        System.out.printf("%n%s, %d tasks (median of %d runs)%n", scenario, inputs.size(), RUNS);

        for (ConcurrencyStyle style : Styles.all()) {
            if (skipSequential && style.name().equals("sequential")) {
                continue;
            }
            warmUp(style, inputs, task);

            double[] millis = new double[RUNS];
            for (int run = 0; run < RUNS; run++) {
                long start = System.nanoTime();
                List<R> output = style.map(inputs, task);
                millis[run] = (System.nanoTime() - start) / 1_000_000.0;
                if (output.size() != inputs.size()) {
                    throw new IllegalStateException(style.name() + " lost results");
                }
            }
            Arrays.sort(millis);
            Result result = new Result(scenario, inputs.size(), style.name(),
                    millis[RUNS / 2], millis[0], millis[RUNS - 1]);
            results.add(result);
            System.out.printf("  %-20s %10.2f ms  (%.2f - %.2f)%n",
                    style.name(), result.median(), result.min(), result.max());
        }
    }

    /** Unmeasured runs, so the JIT compiler is done before timing starts (at least one run). */
    private static <T, R> void warmUp(ConcurrencyStyle style, List<T> inputs, Function<T, R> task) {
        long deadline = System.nanoTime() + WARM_UP.toNanos();
        do {
            style.map(inputs, task);
        } while (System.nanoTime() < deadline);
    }

    private static void write(List<Result> results) throws IOException {
        Files.createDirectories(OUTPUT);

        StringBuilder csv = new StringBuilder("scenario,tasks,style,median_ms,min_ms,max_ms\n");
        for (Result r : results) {
            csv.append(String.format(Locale.ROOT, "%s,%d,%s,%.3f,%.3f,%.3f%n",
                    r.scenario(), r.tasks(), r.style(), r.median(), r.min(), r.max()));
        }
        Files.writeString(OUTPUT.resolve("results.csv"), csv.toString().replace("\r\n", "\n"));

        String machine = "%d cores, Java %s, %s".formatted(Runtime.getRuntime().availableProcessors(),
                Runtime.version().feature(), LocalDate.now());

        for (SvgCharts.Theme theme : SvgCharts.Theme.values()) {
            SvgCharts charts = new SvgCharts(theme);
            String suffix = "-" + theme.name().toLowerCase(Locale.ROOT) + ".svg";

            Files.writeString(OUTPUT.resolve("io" + suffix), charts.bars(
                    "I/O-bound: 1,000 calls of " + IO_LATENCY.toMillis() + " ms",
                    "Median time in ms, shorter is better. " + machine,
                    select(results, "io", 1_000)));
            Files.writeString(OUTPUT.resolve("cpu" + suffix), charts.bars(
                    "CPU-bound: counting primes in " + CPU_TASKS + " ranges",
                    "Median time in ms, shorter is better. " + machine,
                    select(results, "cpu", CPU_TASKS)));
            Files.writeString(OUTPUT.resolve("overhead" + suffix), charts.bars(
                    "Overhead: " + String.format(Locale.ROOT, "%,d", TINY_TASKS) + " tasks that do almost nothing",
                    "Median time in ms, shorter is better. " + machine,
                    select(results, "overhead", TINY_TASKS)));
            Files.writeString(OUTPUT.resolve("scaling" + suffix), charts.lines(
                    "How I/O time grows with the number of calls",
                    "Median time, both axes logarithmic. " + machine,
                    IO_SIZES,
                    List.of(new SvgCharts.Series("thread-pool", "thread pool (one per core)",
                                    series(results, "thread-pool")),
                            new SvgCharts.Series("gatherer", "gatherer (max 256 at once)",
                                    series(results, "gatherer")),
                            new SvgCharts.Series("virtual-threads", "virtual threads (no limit)",
                                    series(results, "virtual-threads")))));
        }
        System.out.println("\nWrote results.csv and charts to " + OUTPUT.toAbsolutePath());
    }

    private static List<Result> select(List<Result> results, String scenario, int tasks) {
        return results.stream()
                .filter(r -> r.scenario().equals(scenario) && r.tasks() == tasks)
                .toList();
    }

    private static List<Double> series(List<Result> results, String style) {
        return results.stream()
                .filter(r -> r.scenario().equals("io") && r.style().equals(style))
                .map(Result::median)
                .toList();
    }
}
