package com.mahennig.async.styles;

import com.mahennig.async.ConcurrencyStyle;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.function.Function;

/**
 * Java 1.0: start one OS thread per task and join them all.
 * Results, errors and interruption all have to be handled by hand.
 */
public final class PlatformThreadsStyle implements ConcurrencyStyle {

    @Override
    public String name() {
        return "platform-threads";
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T, R> List<R> map(List<T> inputs, Function<? super T, ? extends R> task) {
        Object[] results = new Object[inputs.size()];
        Throwable[] errors = new Throwable[inputs.size()];
        List<Thread> threads = new ArrayList<>(inputs.size());

        for (int i = 0; i < inputs.size(); i++) {
            int index = i;
            threads.add(Thread.ofPlatform().name("platform-" + index).start(() -> {
                try {
                    results[index] = task.apply(inputs.get(index));
                } catch (Throwable t) {
                    // Otherwise the exception is only printed and the result silently missing.
                    errors[index] = t;
                }
            }));
        }

        try {
            for (Thread thread : threads) {
                thread.join(); // also makes the array writes visible to this thread
            }
        } catch (InterruptedException e) {
            threads.forEach(Thread::interrupt);
            Thread.currentThread().interrupt();
            throw new CompletionException(e);
        }

        for (Throwable error : errors) {
            if (error != null) {
                throw new CompletionException(error);
            }
        }
        return (List<R>) Arrays.asList(results);
    }
}
