package com.rubyplay.slot.simulation;

/**
 * Immutable value object carrying the final aggregated statistics of a completed simulation run.
 *
 * <p>All statistical fields are plain primitives copied out of the merged
 * {@link WelfordAccumulator} at the end of the run, so this record has no mutable
 * dependencies and is safe to publish across threads.</p>
 *
 * @param rounds        Total number of simulated rounds.
 * @param threadCount   Number of worker threads used.
 * @param betCost       Bet per round in credits.
 * @param modelSource   Human-readable identifier of the loaded math model.
 * @param totalWagered  Sum of all bets in credits.
 * @param totalWon      Sum of all wins in credits.
 * @param meanWin       Average win per round in credits.
 * @param variance      Population variance of the per-round win.
 * @param stdDev        Population standard deviation of the per-round win.
 * @param durationNanos Wall-clock execution time of the simulation loop in nanoseconds.
 */
public record SimulationResult(
        long rounds,
        int threadCount,
        long betCost,
        String modelSource,
        long totalWagered,
        long totalWon,
        double meanWin,
        double variance,
        double stdDev,
        long durationNanos
) {
    /** z-quantile for a two-sided 95% confidence interval of a normally distributed mean. */
    private static final double Z_95 = 1.959963985;

    public SimulationResult {
        if (rounds <= 0) {
            throw new IllegalArgumentException("Rounds must be positive: " + rounds);
        }
        if (threadCount <= 0) {
            throw new IllegalArgumentException("Thread count must be positive: " + threadCount);
        }
        if (durationNanos < 0) {
            throw new IllegalArgumentException("Duration cannot be negative: " + durationNanos);
        }
    }

    /**
     * Return-to-Player achieved by this run, in percent.
     */
    public double rtpPercent() {
        if (totalWagered == 0) {
            return 0.0;
        }
        return (double) totalWon / totalWagered * 100.0;
    }

    /**
     * Half-width of the 95% confidence interval of the RTP, in percentage points.
     *
     * <p>The per-round win is an i.i.d. sample, so by the Central Limit Theorem the
     * standard error of its mean is {@code stdDev / sqrt(rounds)}. Dividing by the bet
     * converts the win interval into an RTP interval:
     * {@code CI = z * stdDev / (sqrt(rounds) * bet) * 100}.</p>
     */
    public double rtpConfidenceHalfWidthPercent() {
        if (rounds == 0 || betCost == 0) {
            return 0.0;
        }
        return Z_95 * stdDev / (Math.sqrt((double) rounds) * betCost) * 100.0;
    }

    /**
     * Simulation throughput in spins per second.
     */
    public double spinsPerSecond() {
        if (durationNanos == 0) {
            return 0.0;
        }
        return rounds / (durationNanos / 1_000_000_000.0);
    }

    /**
     * Wall-clock duration in milliseconds.
     */
    public long durationMillis() {
        return durationNanos / 1_000_000L;
    }
}
