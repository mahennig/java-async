package com.mahennig.async.demos;

import com.mahennig.async.Workloads;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.StructuredTaskScope;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * A typical backend request, written three ways: load the user, then load orders and
 * recommendations in parallel (both need the user), then combine them.
 */
public final class CompositionDemo {

    private static final Duration LATENCY = Duration.ofMillis(100);

    private CompositionDemo() {
    }

    private static String findUser(int id) {
        return Workloads.fetch("user-" + id, LATENCY);
    }

    private static String findOrders(String user) {
        return Workloads.fetch("3 orders of " + user, LATENCY);
    }

    private static String findRecommendations(String user) {
        return Workloads.fetch("5 tips for " + user, LATENCY);
    }

    /** Callback style: non-blocking composition, but control flow becomes method calls. */
    private static CompletableFuture<String> withCompletableFuture(int id, Executor executor) {
        return CompletableFuture.supplyAsync(() -> findUser(id), executor)
                .thenCompose(user -> CompletableFuture
                        .supplyAsync(() -> findOrders(user), executor)
                        .thenCombine(
                                CompletableFuture.supplyAsync(() -> findRecommendations(user), executor),
                                (orders, tips) -> orders + ", " + tips))
                .orTimeout(2, TimeUnit.SECONDS);
    }

    /** Reactive style: a lazy pipeline with a rich operator vocabulary. */
    private static Mono<String> withReactor(int id) {
        return async(() -> findUser(id))
                .flatMap(user -> Mono.zip(
                        async(() -> findOrders(user)),
                        async(() -> findRecommendations(user)),
                        (orders, tips) -> orders + ", " + tips))
                .timeout(Duration.ofSeconds(2));
    }

    private static <T> Mono<T> async(Supplier<T> blockingCall) {
        return Mono.fromSupplier(blockingCall).subscribeOn(Schedulers.boundedElastic());
    }

    /** Direct style: sequential-looking code, normal stack traces, normal try/catch. */
    private static String withStructuredConcurrency(int id) throws InterruptedException {
        String user = findUser(id);
        try (var scope = StructuredTaskScope.open(
                StructuredTaskScope.Joiner.awaitAllSuccessfulOrThrow(),
                config -> config.withTimeout(Duration.ofSeconds(2)))) {
            var orders = scope.fork(() -> findOrders(user));
            var tips = scope.fork(() -> findRecommendations(user));
            scope.join();
            return orders.get() + ", " + tips.get();
        }
    }

    public static void run() throws InterruptedException {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            long start = System.nanoTime();
            print("CompletableFuture", withCompletableFuture(42, executor).join(), start);
        }

        long start = System.nanoTime();
        print("Reactor", withReactor(42).block(), start);

        start = System.nanoTime();
        print("Structured concurrency", withStructuredConcurrency(42), start);

        System.out.printf("%nEach takes about 2 x %d ms instead of 3 x. Compare how the source reads.%n",
                LATENCY.toMillis());
    }

    private static void print(String label, String result, long start) {
        System.out.printf("%-24s %4d ms  %s%n", label, (System.nanoTime() - start) / 1_000_000, result);
    }
}
