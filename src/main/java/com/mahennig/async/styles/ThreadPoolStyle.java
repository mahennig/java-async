package com.mahennig.async.styles;

import com.mahennig.async.ConcurrencyStyle;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;

/**
 * Java 5: a fixed pool of reusable threads and {@link Future}s.
 * Sized to the CPU count, which suits computation but throttles blocking I/O.
 */
public final class ThreadPoolStyle implements ConcurrencyStyle {

    @Override
    public String name() {
        return "thread-pool";
    }

    @Override
    public <T, R> List<R> map(List<T> inputs, Function<? super T, ? extends R> task) {
        int size = Runtime.getRuntime().availableProcessors();

        // ExecutorService is AutoCloseable since Java 19: close() waits for all submitted tasks.
        try (ExecutorService executor = Executors.newFixedThreadPool(size)) {
            List<Future<R>> futures = new ArrayList<>(inputs.size());
            for (T input : inputs) {
                futures.add(executor.submit(() -> task.apply(input)));
            }

            List<R> results = new ArrayList<>(inputs.size());
            for (Future<R> future : futures) {
                results.add(future.get());
            }
            return results;
        } catch (ExecutionException e) {
            throw new CompletionException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CompletionException(e);
        }
    }
}
