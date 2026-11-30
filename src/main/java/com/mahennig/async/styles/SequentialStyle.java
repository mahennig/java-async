package com.mahennig.async.styles;

import com.mahennig.async.ConcurrencyStyle;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** The baseline: one thing after the other on the calling thread. */
public final class SequentialStyle implements ConcurrencyStyle {

    @Override
    public String name() {
        return "sequential";
    }

    @Override
    public <T, R> List<R> map(List<T> inputs, Function<? super T, ? extends R> task) {
        List<R> results = new ArrayList<>(inputs.size());
        for (T input : inputs) {
            results.add(task.apply(input));
        }
        return results;
    }
}
