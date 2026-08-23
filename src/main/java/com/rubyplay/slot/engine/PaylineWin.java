package com.rubyplay.slot.engine;

import com.rubyplay.slot.model.Symbol;

/**
 * Immutable value object representing a single winning line on an active payline.
 * <p>
 * Designed as a {@code record} because it is a pure data carrier with no behavior beyond
 * its accessors — a transparent, canonical representation of a payline win event.
 * </p>
 *
 * @param paylineId      Numeric identifier of the winning payline (e.g. 1, 2, 3).
 * @param paylineName    Human-readable name of the payline (e.g. "Top Row").
 * @param winningSymbol  The symbol that formed the winning combination.
 * @param matchCount     Number of consecutive matching symbols from left to right.
 * @param winAmount      Total win in credits for this payline.
 */
public record PaylineWin(
        int paylineId,
        String paylineName,
        Symbol winningSymbol,
        int matchCount,
        long winAmount
) {
    /**
     * Compact canonical constructor with validation.
     */
    public PaylineWin {
        if (paylineId <= 0) {
            throw new IllegalArgumentException("Payline ID must be positive: " + paylineId);
        }
        if (paylineName == null || paylineName.isBlank()) {
            throw new IllegalArgumentException("Payline name cannot be null or blank");
        }
        if (winningSymbol == null) {
            throw new NullPointerException("Winning symbol cannot be null");
        }
        if (matchCount < 2) {
            throw new IllegalArgumentException("Match count must be >= 2: " + matchCount);
        }
        if (winAmount < 0) {
            throw new IllegalArgumentException("Win amount cannot be negative: " + winAmount);
        }
    }

    @Override
    public String toString() {
        return String.format("PaylineWin[line=%d('%s'), symbol=%s, matches=%d, win=%d]",
                paylineId, paylineName, winningSymbol.getId(), matchCount, winAmount);
    }
}
