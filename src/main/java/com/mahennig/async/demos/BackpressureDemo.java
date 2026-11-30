package com.mahennig.async.demos;

import com.mahennig.async.Workloads;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Flow;
import java.util.concurrent.SubmissionPublisher;
import java.util.concurrent.atomic.AtomicInteger;

/** A fast producer meets a slow consumer: the problem reactive streams were invented for. */
public final class BackpressureDemo {

    private static final Duration CONSUME_TIME = Duration.ofMillis(20);

    private BackpressureDemo() {
    }

    public static void run() throws InterruptedException {
        jdkFlow();
        reactorDrop();
    }

    /** JDK Flow API (Java 9): the subscriber requests items; a full buffer blocks the producer. */
    private static void jdkFlow() throws InterruptedException {
        System.out.println("JDK Flow: small buffer, the producer is blocked until the consumer catches up");
        CountDownLatch done = new CountDownLatch(1);
        long start = System.nanoTime();

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
             var publisher = new SubmissionPublisher<Integer>(executor, 2)) {

            publisher.subscribe(new Flow.Subscriber<>() {
                private Flow.Subscription subscription;

                @Override
                public void onSubscribe(Flow.Subscription subscription) {
                    this.subscription = subscription;
                    subscription.request(1); // pull one item at a time
                }

                @Override
                public void onNext(Integer item) {
                    Workloads.sleep(CONSUME_TIME);
                    log(start, "consumed " + item);
                    subscription.request(1);
                }

                @Override
                public void onError(Throwable error) {
                    log(start, "error " + error);
                    done.countDown();
                }

                @Override
                public void onComplete() {
                    done.countDown();
                }
            });

            for (int i = 1; i <= 8; i++) {
                publisher.submit(i); // blocks while the buffer is full
                log(start, "          produced " + i);
            }
        }
        done.await();
    }

    /** A source that cannot be slowed down (clock, sensor, market feed) must drop or buffer. */
    private static void reactorDrop() {
        System.out.println("\nReactor: the source ticks every 2 ms and cannot wait, so overflow is dropped");
        AtomicInteger dropped = new AtomicInteger();

        Long consumed = Flux.interval(Duration.ofMillis(2))
                .take(200)
                .onBackpressureDrop(item -> dropped.incrementAndGet())
                .publishOn(Schedulers.boundedElastic(), 1)
                .doOnNext(item -> Workloads.sleep(CONSUME_TIME))
                .count()
                .block();

        System.out.printf("consumed %d, dropped %d of 200%n", consumed, dropped.get());
    }

    private static void log(long start, String message) {
        System.out.printf("%4d ms  %s%n", (System.nanoTime() - start) / 1_000_000, message);
    }
}
