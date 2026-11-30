package com.mahennig.async.styles;

import com.mahennig.async.ConcurrencyStyle;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * Java 8: composable futures.
 * Without an explicit executor they run on the common ForkJoinPool, which is small
 * and shared by the whole JVM - a classic trap for blocking I/O.
 */
public final class CompletableFutureStyle implements ConcurrencyStyle {

    @Override
    public String name() {
        return "completable-future";
    }

    @Override
    public <T, R> List<R> map(List<T> inputs, Function<? super T, ? extends R> task) {
        List<CompletableFuture<R>> futures = inputs.stream()
                .map(input -> CompletableFuture.<R>supplyAsync(() -> task.apply(input)))
                .toList();

        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                .thenApply(done -> futures.stream().map(CompletableFuture::join).toList())
                .join();
    }
}
