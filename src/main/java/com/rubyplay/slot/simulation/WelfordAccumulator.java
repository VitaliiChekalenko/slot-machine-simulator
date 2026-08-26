package com.rubyplay.slot.simulation;

/**
 * Thread-local, non-synchronized accumulator implementing Welford's online algorithm
 * for computing streaming mean and variance in a single pass.
 *
 * <h2>Why Welford's algorithm?</h2>
 * <p>Naively accumulating {@code sum} and {@code sumOfSquares} then computing variance
 * as {@code (sumSq - sum²/n) / n} suffers from catastrophic cancellation when values
 * are large and variance is small — a classic floating-point pitfall.
 * Welford's algorithm (Knuth, TAOCP Vol. 2) maintains a running mean {@code M} and
 * a running sum-of-squared-deviations {@code M2} that never cancels:</p>
 *
 * <h2>Parallel merge formula</h2>
 * <p>To combine two independent accumulators (A and B) into one without losing precision,
 * we use Chan et al.'s parallel variant:</p>
 *
 * <p>This class is intentionally <em>not</em> thread-safe — each worker thread owns
 * its own instance, then they are merged into a single result on the calling thread.</p>
 */
public final class WelfordAccumulator {

    private long   count;        // number of observations so far
    private double mean;         // running mean of per-spin win
    private double m2;           // running sum of squared deviations (for variance)
    private long   totalWagered; // total credits bet
    private long   totalWon;     // total credits won

    public WelfordAccumulator() {
        this.count        = 0;
        this.mean         = 0.0;
        this.m2           = 0.0;
        this.totalWagered = 0L;
        this.totalWon     = 0L;
    }

    /**
     * Records one spin's outcome into this accumulator.
     *
     * @param wagered Credits bet on this spin.
     * @param won     Credits won on this spin.
     */
    public void record(long wagered, long won) {
        totalWagered += wagered;
        totalWon     += won;
        count++;

        // Welford's online update for the per-spin win value
        double x      = (double) won;
        double delta  = x - mean;
        mean         += delta / count;
        double delta2 = x - mean;
        m2           += delta * delta2;
    }

    /**
     * Merges another accumulator into this one using Chan's parallel formula.
     * After the call, {@code this} contains the combined statistics of both.
     *
     * @param other The other accumulator to absorb.
     */
    public void merge(WelfordAccumulator other) {
        if (other.count == 0) return;

        long   combinedCount = this.count + other.count;
        double delta         = other.mean - this.mean;

        double combinedMean  = this.mean + delta * ((double) other.count / combinedCount);
        double combinedM2    = this.m2 + other.m2
                + (delta * delta) * ((double) this.count * other.count / combinedCount);

        this.count        = combinedCount;
        this.mean         = combinedMean;
        this.m2           = combinedM2;
        this.totalWagered += other.totalWagered;
        this.totalWon     += other.totalWon;
    }

    /**
     * Return-to-Player percentage: {@code totalWon / totalWagered * 100}.
     *
     * @return RTP in percent (e.g. 93.36).
     */
    public double rtp() {
        if (totalWagered == 0) return 0.0;
        return (double) totalWon / totalWagered * 100.0;
    }

    /**
     * Population standard deviation of the per-spin win amount.
     *
     * @return Standard deviation in credits.
     */
    public double stdDev() {
        if (count < 2) return 0.0;
        return Math.sqrt(m2 / count);
    }

    /**
     * Population variance of the per-spin win amount.
     */
    public double variance() {
        if (count < 2) return 0.0;
        return m2 / count;
    }

    public long   count()        { return count; }
    public double mean()         { return mean; }
    public long   totalWagered() { return totalWagered; }
    public long   totalWon()     { return totalWon; }

    @Override
    public String toString() {
        return String.format(
                "WelfordAccumulator[count=%d, rtp=%.4f%%, mean=%.4f, stdDev=%.4f]",
                count, rtp(), mean, stdDev());
    }
}
