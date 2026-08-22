package com.rubyplay.slot.rng;

import java.util.concurrent.ThreadLocalRandom;

/**
 * High-performance, lock-free {@link RandomNumberGenerator} backed by {@link ThreadLocalRandom}.
 * <p>
 * {@link ThreadLocalRandom} maintains an internal seed per thread, completely eliminating
 * atomic CAS (Compare-And-Swap) contention and synchronization locks that plague shared
 * {@link java.util.Random} instances in multithreaded simulations.
 * </p>
 */
public final class ThreadLocalRandomAdapter implements RandomNumberGenerator {

    private static final ThreadLocalRandomAdapter INSTANCE = new ThreadLocalRandomAdapter();

    public ThreadLocalRandomAdapter() {
    }

    /**
     * Singleton instance accessor.
     */
    public static ThreadLocalRandomAdapter getInstance() {
        return INSTANCE;
    }

    @Override
    public int nextInt(int bound) {
        if (bound <= 0) {
            throw new IllegalArgumentException("Bound must be strictly positive: " + bound);
        }
        return ThreadLocalRandom.current().nextInt(bound);
    }

    @Override
    public int nextInt(int origin, int bound) {
        if (origin >= bound) {
            throw new IllegalArgumentException("Bound must be greater than origin: " + origin + " >= " + bound);
        }
        return ThreadLocalRandom.current().nextInt(origin, bound);
    }

    @Override
    public void nextInts(int[] bounds, int[] target) {
        ThreadLocalRandom current = ThreadLocalRandom.current();
        for (int i = 0; i < target.length; i++) {
            target[i] = current.nextInt(bounds[i]);
        }
    }
}
