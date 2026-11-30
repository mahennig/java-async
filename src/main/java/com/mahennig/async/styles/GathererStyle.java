package com.mahennig.async.styles;

import com.mahennig.async.ConcurrencyStyle;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Gatherers;

/**
 * Java 24: {@code Gatherers.mapConcurrent} - virtual threads inside a stream pipeline,
 * with a built-in concurrency limit and results in encounter order.
 */
public final class GathererStyle implements ConcurrencyStyle {

    private static final int MAX_IN_FLIGHT = 256;

    @Override
    public String name() {
        return "gatherer";
    }

    @Override
    public <T, R> List<R> map(List<T> inputs, Function<? super T, ? extends R> task) {
        return inputs.stream()
                .gather(Gatherers.<T, R>mapConcurrent(MAX_IN_FLIGHT, task))
                .toList();
    }
}
