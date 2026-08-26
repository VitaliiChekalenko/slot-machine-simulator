package com.rubyplay.slot.simulation;

/**
 * Immutable configuration record for the high-performance simulation loop.
 *
 * <p>Using a {@code record} because this is a pure parameter carrier with no behaviour.
 * The compact constructor validates all constraints fail-fast so the runner never
 * receives an invalid configuration.</p>
 *
 * @param totalRounds   Total number of spins to simulate (e.g. 10_000_000).
 * @param threadCount   Number of concurrent worker threads (defaults to available processors).
 * @param modelResource Classpath resource name of the JSON math model
 *                      (e.g. {@code "rubyplay_math_model.json"}).
 */
public record SimulationConfig(
        long totalRounds,
        int  threadCount,
        String modelResource
) {
    /** Default round count for a statistically stable RTP estimate. */
    public static final long DEFAULT_ROUNDS = 10_000_000L;

    public SimulationConfig {
        if (totalRounds <= 0) {
            throw new IllegalArgumentException("Total rounds must be positive: " + totalRounds);
        }
        if (threadCount <= 0) {
            throw new IllegalArgumentException("Thread count must be positive: " + threadCount);
        }
        if (modelResource == null || modelResource.isBlank()) {
            throw new IllegalArgumentException("Model resource name cannot be null or blank");
        }
    }

    /**
     * Convenience factory using all available CPU cores.
     *
     * @param totalRounds   Total spins.
     * @param modelResource Classpath resource name.
     */
    public static SimulationConfig of(long totalRounds, String modelResource) {
        return new SimulationConfig(totalRounds, Runtime.getRuntime().availableProcessors(), modelResource);
    }

    /**
     * Default 10 M-round config for the Rubyplay PAR-sheet model.
     */
    public static SimulationConfig defaultRubyplay() {
        return of(DEFAULT_ROUNDS, "rubyplay_math_model.json");
    }

    /**
     * Default 10 M-round config for the task prompt math model.
     */
    public static SimulationConfig defaultPrompt() {
        return of(DEFAULT_ROUNDS, "math_model.json");
    }
}
