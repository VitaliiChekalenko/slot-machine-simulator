package com.rubyplay.slot.engine;

import com.rubyplay.slot.model.GridOutcome;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable value object representing the complete result of one spin evaluation.
 * <p>
 * Aggregates all individual {@link PaylineWin} line wins, the scatter win component,
 * and the evaluated {@link GridOutcome} that produced this result.
 * </p>
 *
 * @param totalWin    Sum of all payline wins and scatter win in credits.
 * @param lineWins    Ordered list of all individual payline wins (empty if none).
 * @param scatterWin  Scatter payout in credits (0 if no scatter trigger).
 * @param scatterCount Number of scatter symbols found across the visible grid.
 * @param gridOutcome The visible grid that was evaluated to produce this result.
 */
public record SpinResult(
        long totalWin,
        List<PaylineWin> lineWins,
        long scatterWin,
        int scatterCount,
        GridOutcome gridOutcome
) {
    /**
     * Compact canonical constructor — defensively copies the list and validates state.
     */
    public SpinResult {
        Objects.requireNonNull(gridOutcome, "GridOutcome cannot be null");
        if (lineWins == null) {
            lineWins = List.of();
        } else {
            lineWins = Collections.unmodifiableList(List.copyOf(lineWins));
        }
        if (totalWin < 0) {
            throw new IllegalArgumentException("Total win cannot be negative: " + totalWin);
        }
        if (scatterWin < 0) {
            throw new IllegalArgumentException("Scatter win cannot be negative: " + scatterWin);
        }
        if (scatterCount < 0) {
            throw new IllegalArgumentException("Scatter count cannot be negative: " + scatterCount);
        }
    }

    /**
     * Returns {@code true} if this spin produced any win (line or scatter).
     */
    public boolean isWin() {
        return totalWin > 0;
    }

    /**
     * Returns the number of winning paylines triggered.
     */
    public int winningLineCount() {
        return lineWins.size();
    }

    /**
     * Returns {@code true} if the scatter feature was triggered.
     */
    public boolean isScatterTriggered() {
        return scatterWin > 0;
    }

    @Override
    public String toString() {
        return String.format(
                "SpinResult[totalWin=%d, lines=%d, scatterWin=%d, scatterCount=%d]",
                totalWin, lineWins.size(), scatterWin, scatterCount);
    }
}
