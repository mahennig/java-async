package com.mahennig.async.demos;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.StructuredTaskScope;

/**
 * How does request context (user, trace id) reach concurrent code?
 * ScopedValue (final in Java 25, JEP 506) versus the old ThreadLocal.
 */
public final class ContextDemo {

    private static final ScopedValue<String> USER = ScopedValue.newInstance();
    private static final ThreadLocal<String> LEGACY_USER = new ThreadLocal<>();

    private ContextDemo() {
    }

    public static void run() {
        LEGACY_USER.set("alice");
        try {
            ScopedValue.where(USER, "alice").run(() -> {
                System.out.println("caller            : " + describe());
                System.out.println("CompletableFuture : "
                        + CompletableFuture.supplyAsync(ContextDemo::describe).join());

                try (var scope = StructuredTaskScope.open()) {
                    var subtask = scope.fork(ContextDemo::describe);
                    scope.join();
                    System.out.println("structured fork   : " + subtask.get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        } finally {
            // Forgetting this leaks the value into the next task on a pooled thread.
            LEGACY_USER.remove();
        }
        System.out.println("after the scope   : " + describe());
    }

    private static String describe() {
        return "ScopedValue=%s, ThreadLocal=%s".formatted(USER.orElse("<unbound>"), LEGACY_USER.get());
    }
}
