package com.mahennig.async.styles;

import com.mahennig.async.ConcurrencyStyle;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;
import java.util.function.Function;

/**
 * Java 7: divide and conquer on a work-stealing pool.
 * Built for recursive CPU-bound problems, not for blocking calls.
 */
public final class ForkJoinStyle implements ConcurrencyStyle {

    @Override
    public String name() {
        return "fork-join";
    }

    @Override
    public <T, R> List<R> map(List<T> inputs, Function<? super T, ? extends R> task) {
        try (ForkJoinPool pool = new ForkJoinPool()) {
            return pool.invoke(new MapTask<T, R>(inputs, task));
        }
    }

    @SuppressWarnings("serial") // never serialized
    private static final class MapTask<T, R> extends RecursiveTask<List<R>> {

        private final List<T> inputs;
        private final Function<? super T, ? extends R> task;

        MapTask(List<T> inputs, Function<? super T, ? extends R> task) {
            this.inputs = inputs;
            this.task = task;
        }

        @Override
        protected List<R> compute() {
            if (inputs.size() <= 1) {
                List<R> result = new ArrayList<>(1);
                for (T input : inputs) {
                    result.add(task.apply(input));
                }
                return result;
            }
            int middle = inputs.size() / 2;
            var left = new MapTask<T, R>(inputs.subList(0, middle), task);
            var right = new MapTask<T, R>(inputs.subList(middle, inputs.size()), task);

            left.fork();                           // queue one half, idle workers can steal it
            List<R> rightResult = right.compute(); // work on the other half right here
            List<R> result = new ArrayList<>(left.join());
            result.addAll(rightResult);
            return result;
        }
    }
}
