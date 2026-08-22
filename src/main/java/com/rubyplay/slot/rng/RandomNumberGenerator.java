package com.rubyplay.slot.rng;

/**
 * Interface abstraction for pseudorandom number generation.
 * <p>
 * Decouples the simulation engine from concrete RNG implementations, facilitating
 * deterministic testing, mock generation, and high-performance multithreaded execution.
 * </p>
 */
public interface RandomNumberGenerator {

    /**
     * Generates a pseudorandom integer uniformly distributed between 0 (inclusive) and bound (exclusive).
     *
     * @param bound the upper bound (exclusive). Must be positive.
     * @return a pseudorandom {@code int} value between 0 (inclusive) and {@code bound} (exclusive).
     */
    int nextInt(int bound);

    /**
     * Generates a pseudorandom integer uniformly distributed between origin (inclusive) and bound (exclusive).
     *
     * @param origin the least value returned (inclusive).
     * @param bound  the upper bound (exclusive). Must be greater than origin.
     * @return a pseudorandom {@code int} value between {@code origin} and {@code bound}.
     */
    default int nextInt(int origin, int bound) {
        if (origin >= bound) {
            throw new IllegalArgumentException("Bound must be greater than origin");
        }
        return origin + nextInt(bound - origin);
    }

    /**
     * Fills the {@code target} array with pseudorandom integers, where each index {@code i}
     * is bounded by {@code bounds[i]}.
     * <p>
     * Designed for high-throughput zero-allocation spin generation.
     * </p>
     *
     * @param bounds Array of upper bounds for each dimension.
     * @param target Pre-allocated array to receive the random stop indices.
     */
    default void nextInts(int[] bounds, int[] target) {
        for (int i = 0; i < target.length; i++) {
            target[i] = nextInt(bounds[i]);
        }
    }
}
