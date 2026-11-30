package com.mahennig.async;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ConcurrencyStyleTest {

    static List<ConcurrencyStyle> styles() {
        return Styles.all();
    }

    @ParameterizedTest
    @MethodSource("styles")
    void returnsResultsInInputOrder(ConcurrencyStyle style) {
        List<Integer> inputs = IntStream.range(0, 50).boxed().toList();

        // Varying latency, so completion order differs from input order.
        List<Integer> results = style.map(inputs,
                i -> Workloads.fetch(i * 2, Duration.ofMillis((50 - i) % 7)));

        assertEquals(inputs.stream().map(i -> i * 2).toList(), results);
    }

    @ParameterizedTest
    @MethodSource("styles")
    void handlesEmptyInput(ConcurrencyStyle style) {
        assertEquals(List.of(), style.map(List.<Integer>of(), i -> i));
    }

    @ParameterizedTest
    @MethodSource("styles")
    void propagatesTaskFailure(ConcurrencyStyle style) {
        RuntimeException thrown = assertThrows(RuntimeException.class,
                () -> style.map(List.of(1, 2, 3), i -> {
                    if (i == 2) {
                        throw new IllegalStateException("boom");
                    }
                    return i;
                }));

        Throwable cause = thrown;
        // Fork/join rethrows a copy that wraps the original, so look at the root cause.
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        assertInstanceOf(IllegalStateException.class, cause);
        assertEquals("boom", cause.getMessage());
    }
}
