package com.mahennig.async;

import java.util.List;
import java.util.function.Function;

/**
 * One way of applying a task to many inputs.
 * <p>
 * Every style solves exactly this problem, so the implementations can be compared line by line
 * and measured against each other.
 */
public interface ConcurrencyStyle {

    /** Short name used in the result tables. */
    String name();

    /**
     * Applies {@code task} to every input and returns the results in input order.
     * If a task throws, this method throws too; the original exception is the thrown
     * exception itself or one of its causes.
     */
    <T, R> List<R> map(List<T> inputs, Function<? super T, ? extends R> task);
}
