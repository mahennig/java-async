package com.mahennig.async.styles;

import com.mahennig.async.ConcurrencyStyle;

import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.StructuredTaskScope;
import java.util.concurrent.StructuredTaskScope.Joiner;
import java.util.concurrent.StructuredTaskScope.Subtask;
import java.util.function.Function;

/**
 * Java 25 (preview, JEP 505): subtasks live and die with a lexical scope.
 * The first failure cancels all siblings, and no subtask outlives the block.
 */
public final class StructuredConcurrencyStyle implements ConcurrencyStyle {

    @Override
    public String name() {
        return "structured";
    }

    @Override
    public <T, R> List<R> map(List<T> inputs, Function<? super T, ? extends R> task) {
        try (var scope = StructuredTaskScope.open(Joiner.<R>awaitAllSuccessfulOrThrow())) {
            List<Subtask<R>> subtasks = inputs.stream()
                    .map(input -> scope.<R>fork(() -> task.apply(input)))
                    .toList();

            scope.join(); // throws FailedException as soon as any subtask fails

            return subtasks.stream().map(Subtask::get).toList();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CompletionException(e);
        }
    }
}
