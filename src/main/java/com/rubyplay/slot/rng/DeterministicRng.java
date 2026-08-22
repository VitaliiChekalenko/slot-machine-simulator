package com.rubyplay.slot.rng;

import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Deterministic RNG implementation for automated unit tests and reproducible scenario execution.
 */
public final class DeterministicRng implements RandomNumberGenerator {

    private final int[] sequence;
    private final AtomicInteger pointer = new AtomicInteger(0);

    /**
     * Constructs a deterministic RNG that produces the specified integer sequence cyclically.
     */
    public DeterministicRng(int... sequence) {
        Objects.requireNonNull(sequence, "Sequence cannot be null");
        if (sequence.length == 0) {
            throw new IllegalArgumentException("Sequence must contain at least one value");
        }
        this.sequence = Arrays.copyOf(sequence, sequence.length);
    }

    @Override
    public int nextInt(int bound) {
        int index = pointer.getAndIncrement();
        int value = sequence[Math.floorMod(index, sequence.length)];
        return Math.floorMod(value, bound);
    }

    public void reset() {
        pointer.set(0);
    }
}
