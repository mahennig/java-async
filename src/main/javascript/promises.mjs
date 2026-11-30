// The same ideas in JavaScript: one thread and an event loop, so no two pieces of your
// code run in parallel unless you start workers. Run: node src/main/javascript/promises.mjs

import { setTimeout as sleep } from 'node:timers/promises';

async function compute(n, ms = 100) {
    await sleep(ms);
    if (n < 0) {
        throw new Error(`invalid input ${n}`);
    }
    return n * 2;
}

async function timed(label, action) {
    const start = performance.now();
    let outcome;
    try {
        outcome = JSON.stringify(await action());
    } catch (error) {
        outcome = `ERROR: ${error.message}`;
    }
    const millis = String(Math.round(performance.now() - start)).padStart(4);
    console.log(`${label.padEnd(22)} ${millis} ms  ${outcome}`);
}

const inputs = [1, 2, 3, 4, 5];

// Promise chain (compare: CompletableFuture.thenApply)
await timed('then chain', () => compute(4).then(n => n + 1).then(n => n * 4));

// A catch at the end: the failure skips all remaining steps
await timed('catch at end', () =>
    compute(-4).then(n => n + 1).catch(error => `recovered: ${error.message}`));

// A catch in the middle recovers, and the chain continues with its return value
await timed('catch in the middle', () => compute(-4).catch(() => 0).then(n => n + 1));

// async/await reads sequentially, and here it also runs sequentially
await timed('await in a loop', async () => {
    const results = [];
    for (const n of inputs) {
        results.push(await compute(n));
    }
    return results;
});

// Start everything first, then wait (compare: CompletableFuture.allOf)
await timed('Promise.all', () => Promise.all(inputs.map(n => compute(n))));

// Fails fast, but the other operation keeps running: a promise cannot be cancelled
await timed('all with a failure', () => Promise.all([compute(-1, 20), compute(2, 200)]));

await timed('allSettled', async () =>
    (await Promise.allSettled([compute(-1), compute(2)])).map(result => result.status));

await timed('race (first settled)', () => Promise.race([compute(1, 200), compute(2, 50)]));

await timed('any (first success)', () => Promise.any([compute(-1, 20), compute(2, 50)]));
