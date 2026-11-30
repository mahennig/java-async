package com.mahennig.async.styles;

import com.mahennig.async.ConcurrencyStyle;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.function.Function;

/**
 * Reactive streams with Project Reactor: describe a pipeline, then subscribe.
 * Reactive shines with non-blocking drivers; blocking calls like the ones here have to
 * be moved to a scheduler meant for them.
 */
public final class ReactorStyle implements ConcurrencyStyle {

    private static final int MAX_IN_FLIGHT = 256;

    @Override
    public String name() {
        return "reactor";
    }

    @Override
    public <T, R> List<R> map(List<T> inputs, Function<? super T, ? extends R> task) {
        return Flux.fromIterable(inputs)
                // runs concurrently, but emits in input order
                .flatMapSequential(input -> Mono.<R>fromCallable(() -> task.apply(input))
                                .subscribeOn(Schedulers.boundedElastic()),
                        MAX_IN_FLIGHT)
                .collectList()
                .block(); // only to fit the blocking interface; a reactive app returns the Mono
    }
}
