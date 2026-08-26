package com.rubyplay.slot.simulation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;
import static org.assertj.core.data.Percentage.withPercentage;

/**
 * Numerical tests of the streaming statistics core: correctness of Welford's update,
 * the split/merge invariance of Chan's parallel formula (the property the whole
 * concurrent design rests on), and the catastrophic-cancellation scenario that
 * justifies choosing Welford over the naive sum-of-squares approach.
 */
@DisplayName("Welford Accumulator Numerical Tests")
class WelfordAccumulatorTest {

    /** Deterministic pseudo win-stream shaped like slot payouts (mostly 0, rare spikes). */
    private static long[] winStream(int size, long seed) {
        Random random = new Random(seed);
        long[] values = new long[size];
        for (int i = 0; i < size; i++) {
            int roll = random.nextInt(100);
            if (roll < 84) {
                values[i] = 0;                            // losing spin
            } else if (roll < 99) {
                values[i] = 10L + random.nextInt(90);     // small win
            } else {
                values[i] = 2000L;                        // rare spike
            }
        }
        return values;
    }

    @Test
    @DisplayName("Mean and variance match a direct two-pass computation")
    void matchesTwoPassComputation() {
        long[] wins = winStream(100_000, 7L);

        WelfordAccumulator acc = new WelfordAccumulator();
        for (long win : wins) {
            acc.record(10, win);
        }

        double mean = 0;
        for (long w : wins) mean += w;
        mean /= wins.length;
        double m2 = 0;
        for (long w : wins) m2 += (w - mean) * (w - mean);
        double variance = m2 / wins.length;

        assertThat(acc.count()).isEqualTo(wins.length);
        assertThat(acc.mean()).isCloseTo(mean, withPercentage(1e-9));
        assertThat(acc.variance()).isCloseTo(variance, withPercentage(1e-7));
        assertThat(acc.stdDev()).isCloseTo(Math.sqrt(variance), withPercentage(1e-7));
    }

    @ParameterizedTest(name = "split at {0}: merged result equals single-pass result")
    @ValueSource(ints = {1, 2, 999, 25_000, 49_999, 99_999})
    @DisplayName("Chan merge is split-point invariant")
    void mergeIsSplitInvariant(int splitPoint) {
        long[] wins = winStream(100_000, 11L);

        WelfordAccumulator single = new WelfordAccumulator();
        for (long win : wins) {
            single.record(10, win);
        }

        WelfordAccumulator left = new WelfordAccumulator();
        WelfordAccumulator right = new WelfordAccumulator();
        for (int i = 0; i < splitPoint; i++) left.record(10, wins[i]);
        for (int i = splitPoint; i < wins.length; i++) right.record(10, wins[i]);
        left.merge(right);

        assertThat(left.count()).isEqualTo(single.count());
        assertThat(left.totalWagered()).isEqualTo(single.totalWagered());
        assertThat(left.totalWon()).isEqualTo(single.totalWon());
        assertThat(left.mean()).isCloseTo(single.mean(), withPercentage(1e-9));
        assertThat(left.variance()).isCloseTo(single.variance(), withPercentage(1e-7));
        assertThat(left.rtp()).isCloseTo(single.rtp(), withPercentage(1e-9));
    }

    @Test
    @DisplayName("Merging an empty accumulator is a no-op in both directions")
    void emptyMergeIsNoOp() {
        WelfordAccumulator filled = new WelfordAccumulator();
        filled.record(10, 500);
        filled.record(10, 0);

        WelfordAccumulator empty = new WelfordAccumulator();
        double meanBefore = filled.mean();
        filled.merge(empty);
        assertThat(filled.count()).isEqualTo(2);
        assertThat(filled.mean()).isEqualTo(meanBefore);

        WelfordAccumulator target = new WelfordAccumulator();
        target.merge(filled);
        assertThat(target.count()).isEqualTo(2);
        assertThat(target.mean()).isCloseTo(meanBefore, withPercentage(1e-9));
        assertThat(target.totalWon()).isEqualTo(500);
    }

    @Test
    @DisplayName("Survives catastrophic cancellation where naive sum-of-squares fails")
    void numericallyStableUnderLargeOffset() {
        int n = 1_000_000;
        long base = 1_000_000_000L;

        WelfordAccumulator acc = new WelfordAccumulator();
        double naiveSum = 0;
        double naiveSumSq = 0;
        for (int i = 0; i < n; i++) {
            long value = base + (i % 2);        // alternating base, base+1
            acc.record(10, value);
            naiveSum += value;
            naiveSumSq += (double) value * value;
        }

        double trueVariance = 0.25;
        double naiveVariance = (naiveSumSq - naiveSum * naiveSum / n) / n;

        assertThat(acc.variance()).isCloseTo(trueVariance, offset(1e-3));
        assertThat(Math.abs(naiveVariance - trueVariance)).isGreaterThan(1.0);
    }

    @Test
    @DisplayName("RTP and totals use exact long arithmetic")
    void rtpUsesExactTotals() {
        WelfordAccumulator acc = new WelfordAccumulator();
        acc.record(10, 5);
        acc.record(10, 0);
        acc.record(10, 25);

        assertThat(acc.totalWagered()).isEqualTo(30);
        assertThat(acc.totalWon()).isEqualTo(30);
        assertThat(acc.rtp()).isEqualTo(100.0);
    }
}
