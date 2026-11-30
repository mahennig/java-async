package com.mahennig.async;

import java.time.Duration;
import java.util.concurrent.CompletionException;
import java.util.stream.IntStream;

/** The two kinds of work that behave completely differently under concurrency. */
public final class Workloads {

    private Workloads() {
    }

    /** I/O-bound: the thread only waits, as it would for a database or HTTP call. */
    public static void sleep(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CompletionException(e);
        }
    }

    /** A fake remote call. */
    public static <T> T fetch(T value, Duration latency) {
        sleep(latency);
        return value;
    }

    /** CPU-bound: count the primes in {@code [from, from + length)} by trial division. */
    public static long countPrimes(int from, int length) {
        return IntStream.range(from, from + length).filter(Workloads::isPrime).count();
    }

    private static boolean isPrime(int n) {
        if (n < 2) {
            return false;
        }
        for (int divisor = 2; (long) divisor * divisor <= n; divisor++) {
            if (n % divisor == 0) {
                return false;
            }
        }
        return true;
    }
}
