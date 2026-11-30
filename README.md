# java-async

Ten ways to run code concurrently in **Java 25**, all solving the same problem, so you can compare
how they read and measure how they behave.

## Getting started

You need [JDK 25](https://adoptium.net/temurin/releases/?version=25). Gradle comes with the wrapper.

```bash
git clone https://github.com/mahennig/java-async.git
cd java-async
./gradlew run                    # all demos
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

## What to look for

Sample from a 20-core Windows machine; your numbers will differ.

**I/O-bound** (200 calls of 25 ms)

| Style | Time |
|---|---|
| sequential | ~5100 ms |
| thread-pool, fork-join, completable-future, parallel-stream | ~270-290 ms |
| platform-threads, reactor | ~50-70 ms |
| virtual-threads, structured, gatherer | ~30-40 ms |

Pools sized to the CPU count can only wait for about 20 things at once.

**CPU-bound:** every concurrent style lands in roughly the same place (~60 ms vs ~500 ms sequential).
The cores are the limit, and virtual threads do not add any.

**Failure** (40 tasks of 300 ms, one fails after 50 ms)

- `structured`, `reactor` and `gatherer` report the failure after about 50-60 ms and cancel the rest.
- `thread-pool`, `virtual-threads`, `completable-future` and others report it only after the
  remaining work has run, although the result is already lost.
- `parallel-stream` can return to the caller while tasks are **still running**.
- Cancellation means interruption and is cooperative: a task that ignores interrupts keeps going.

These results describe the implementations in this project. For example, an executor-based style can
fail faster if you call `shutdownNow()` on the first error.

The timings are single runs meant to show orders of magnitude, not rigorous benchmarks
(use [JMH](https://github.com/openjdk/jmh) for that).

## JavaScript, for contrast

[`promises.mjs`](src/main/javascript/promises.mjs) shows promise chains, `async`/`await` and the
`Promise` combinators:

```bash
node src/main/javascript/promises.mjs
```
