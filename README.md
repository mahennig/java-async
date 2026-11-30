# java-async

Ten ways to run code concurrently in **Java 25**, all solving the same problem, so you can compare
how they read and measure how they behave.

## Getting started

You need [JDK 25](https://adoptium.net/temurin/releases/?version=25). Gradle comes with the wrapper.

```bash
git clone https://github.com/mahennig/java-async.git
cd java-async
./gradlew run                    # all demos except the benchmark
./gradlew run --args="failure"   # just one (or several)
./gradlew test
```

On Windows use `gradlew.bat` (PowerShell: `.\gradlew run`). On Windows, JDK 25 can be installed with
`winget install EclipseAdoptium.Temurin.25.JDK`.

Structured concurrency is still a preview API in Java 25, so the build passes `--enable-preview`.

## The styles

Each one implements [`ConcurrencyStyle`](src/main/java/com/mahennig/async/ConcurrencyStyle.java):
apply a task to a list of inputs and return the results in order.

| Style | Since | Runs on | Good for | Watch out for |
|---|---|---|---|---|
| [sequential](src/main/java/com/mahennig/async/styles/SequentialStyle.java) | 1.0 | calling thread | the baseline | no concurrency |
| [platform-threads](src/main/java/com/mahennig/async/styles/PlatformThreadsStyle.java) | 1.0 | one OS thread per task | understanding the basics | expensive threads, manual error handling |
| [thread-pool](src/main/java/com/mahennig/async/styles/ThreadPoolStyle.java) | 5 | fixed pool | bounded, CPU-bound work | pool size limits blocking I/O |
| [fork-join](src/main/java/com/mahennig/async/styles/ForkJoinStyle.java) | 7 | work-stealing pool | recursive divide and conquer | blocking calls |
| [completable-future](src/main/java/com/mahennig/async/styles/CompletableFutureStyle.java) | 8 | common pool by default | composing async steps | shared pool, no real cancellation |
| [parallel-stream](src/main/java/com/mahennig/async/styles/ParallelStreamStyle.java) | 8 | common pool + caller | CPU-bound data processing | shared pool, no control over it |
| [reactor](src/main/java/com/mahennig/async/styles/ReactorStyle.java) | library | Reactor schedulers | streams, backpressure, non-blocking drivers | learning curve, hard stack traces |
| [virtual-threads](src/main/java/com/mahennig/async/styles/VirtualThreadsStyle.java) | 21 | one virtual thread per task | lots of blocking I/O | no gain for CPU work, limit scarce resources yourself |
| [structured](src/main/java/com/mahennig/async/styles/StructuredConcurrencyStyle.java) | 25 (preview) | virtual threads | related subtasks of one request | API may still change |
| [gatherer](src/main/java/com/mahennig/async/styles/GathererStyle.java) | 24 | virtual threads | bounded concurrency in a stream | only fits pipeline-shaped work |

## The demos

| Name | Question it answers |
|---|---|
| `compare` | How fast is each style for I/O-bound and for CPU-bound work, and how many threads does it use? |
| `failure` | One task fails early: what happens to the others? |
| `composition` | How does "load user, then orders and tips in parallel" read as CompletableFuture, Reactor and structured code? |
| `backpressure` | What happens when the producer is faster than the consumer? (JDK `Flow` and Reactor) |
| `context` | Does request context reach other threads? (`ScopedValue` vs `ThreadLocal`) |
| `benchmark` | How do the times compare across workloads and sizes? Only runs when named. |

## Benchmark

```bash
./gradlew run --args="benchmark"   # takes about 8 minutes, rewrites docs/benchmark
```

Each case is warmed up for one second, then measured 5 times; the median is shown. The numbers below
come from one 20-core Windows machine, so yours will differ. All data, including minimum and maximum,
is in [`results.csv`](docs/benchmark/results.csv).

### Waiting (I/O-bound)

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/benchmark/io-dark.svg">
  <img alt="Bar chart: for 1,000 calls of 25 ms, virtual threads and structured concurrency take about 30 ms, CPU-sized pools about 1,300 to 1,400 ms" src="docs/benchmark/io-light.svg">
</picture>

Sequential is left out here: it would need at least 25 seconds. What matters is how many calls a style
lets wait at the same time:

- thread pool, fork/join, `CompletableFuture`, parallel stream: about one per core
- Reactor: the size of `boundedElastic`, by default 10 per core (200 here)
- gatherer: the limit set in this project (256)
- platform threads, virtual threads, structured: all of them

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/benchmark/scaling-dark.svg">
  <img alt="Line chart: with more calls, thread pool time grows first, then the gatherer limited to 256, while virtual threads stay almost flat" src="docs/benchmark/scaling-light.svg">
</picture>

| Calls of 25 ms | 10 | 100 | 1,000 | 10,000 |
|---|--:|--:|--:|--:|
| sequential | 257 ms | 2,560 ms | skipped | skipped |
| thread pool | 29 ms | 138 ms | 1,292 ms | 12,811 ms |
| platform threads | 28 ms | 42 ms | 95 ms | 732 ms |
| reactor | 27 ms | 27 ms | 180 ms | 1,519 ms |
| gatherer | 26 ms | 27 ms | 106 ms | 1,044 ms |
| virtual threads | 27 ms | 27 ms | 28 ms | 33 ms |
| structured | 27 ms | 27 ms | 29 ms | 37 ms |

### Computing (CPU-bound)

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/benchmark/cpu-dark.svg">
  <img alt="Bar chart: sequential takes about 2,250 ms, every concurrent style between 210 and 230 ms" src="docs/benchmark/cpu-light.svg">
</picture>

Every concurrent style is about 10 times faster than sequential and they are all close together. The
cores are the limit, and virtual threads do not add any.

### Cost of the style itself

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/benchmark/overhead-dark.svg">
  <img alt="Bar chart: for 10,000 trivial tasks, platform threads take about 700 ms, reactor 22 ms, all others under 5 ms" src="docs/benchmark/overhead-light.svg">
</picture>

With nothing to do per task, concurrency only costs time: plain sequential code is as fast as anything
(0.02 ms). Parallel streams keep up because they hand out chunks of elements rather than one task per
element. Creating 10,000 OS threads is by far the most expensive option.

## Failure behaviour

From the `failure` demo: 40 tasks of 300 ms, one of which fails after 50 ms.

- `structured`, `reactor` and `gatherer` report the failure after about 50-60 ms and cancel the rest.
- `thread-pool`, `virtual-threads`, `completable-future` and others report it only after the
  remaining work has run, although the result is already lost.
- `parallel-stream` can return to the caller while tasks are **still running**.
- Cancellation means interruption and is cooperative: a task that ignores interrupts keeps going.

These results describe the implementations in this project. For example, an executor-based style can
fail faster if you call `shutdownNow()` on the first error.

The demos and this benchmark show orders of magnitude. For rigorous measurements use
[JMH](https://github.com/openjdk/jmh).

## JavaScript, for contrast

[`promises.mjs`](src/main/javascript/promises.mjs) shows promise chains, `async`/`await` and the
`Promise` combinators:

```bash
node src/main/javascript/promises.mjs
```
