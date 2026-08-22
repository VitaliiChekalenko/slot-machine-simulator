package com.rubyplay.slot.rng;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Random Number Generator Specification Tests")
class RandomNumberGeneratorTest {

    @Test
    @DisplayName("ThreadLocalRandomAdapter should produce values within bounds")
    void threadLocalRandomBounds() {
        RandomNumberGenerator rng = ThreadLocalRandomAdapter.getInstance();

        int bound = 10;
        int[] counts = new int[bound];
        int iterations = 100_000;

        for (int i = 0; i < iterations; i++) {
            int val = rng.nextInt(bound);
            assertThat(val).isGreaterThanOrEqualTo(0).isLessThan(bound);
            counts[val]++;
        }

        for (int i = 0; i < bound; i++) {
            assertThat(counts[i]).isGreaterThan(5000);
        }

        for (int i = 0; i < 1000; i++) {
            int val = rng.nextInt(10, 20);
            assertThat(val).isBetween(10, 19);
        }

        int[] bounds = new int[]{10, 20, 30};
        int[] targets = new int[3];
        rng.nextInts(bounds, targets);
        assertThat(targets[0]).isBetween(0, 9);
        assertThat(targets[1]).isBetween(0, 19);
        assertThat(targets[2]).isBetween(0, 29);
    }

    @Test
    @DisplayName("ThreadLocalRandomAdapter should reject invalid bounds")
    void invalidBounds() {
        RandomNumberGenerator rng = ThreadLocalRandomAdapter.getInstance();

        assertThatThrownBy(() -> rng.nextInt(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> rng.nextInt(-5))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> rng.nextInt(10, 5))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("DeterministicRng should produce predictable cyclic sequences")
    void deterministicRngSequence() {
        DeterministicRng rng = new DeterministicRng(4, 7, 2);

        assertThat(rng.nextInt(10)).isEqualTo(4);
        assertThat(rng.nextInt(10)).isEqualTo(7);
        assertThat(rng.nextInt(10)).isEqualTo(2);

        assertThat(rng.nextInt(10)).isEqualTo(4);

        rng.reset();
        assertThat(rng.nextInt(10)).isEqualTo(4);
    }

    @Test
    @DisplayName("ThreadLocalRandomAdapter should execute concurrently across threads without errors")
    void multithreadedExecution() throws InterruptedException {
        RandomNumberGenerator rng = ThreadLocalRandomAdapter.getInstance();
        int threads = 8;
        int spinsPerThread = 50_000;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch latch = new CountDownLatch(threads);
        AtomicBoolean hasError = new AtomicBoolean(false);

        for (int t = 0; t < threads; t++) {
            executor.submit(() -> {
                try {
                    for (int i = 0; i < spinsPerThread; i++) {
                        int r = rng.nextInt(61);
                        if (r < 0 || r >= 61) {
                            hasError.set(true);
                        }
                    }
                } catch (Exception e) {
                    hasError.set(true);
                } finally {
                    latch.countDown();
                }
            });
        }

        boolean completed = latch.await(5, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(completed).isTrue();
        assertThat(hasError.get()).isFalse();
    }
}
