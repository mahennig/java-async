package com.mahennig.async.styles;

import com.mahennig.async.ConcurrencyStyle;

import java.util.List;
import java.util.function.Function;

/**
 * Java 8: declarative data parallelism, one method call away.
 * Uses the common ForkJoinPool plus the calling thread.
 */
public final class ParallelStreamStyle implements ConcurrencyStyle {

    @Override
    public String name() {
        return "parallel-stream";
    }

    @Override
    public <T, R> List<R> map(List<T> inputs, Function<? super T, ? extends R> task) {
        return inputs.parallelStream()
                .<R>map(task)
                .toList();
    }
}
