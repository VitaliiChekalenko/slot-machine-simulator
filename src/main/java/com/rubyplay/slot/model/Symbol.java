package com.rubyplay.slot.model;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable domain model representing a slot game symbol and its payout properties.
 * <p>
 * Symbols can act as standard line-paying symbols, Wild (joker substituting for other symbols),
 * or Scatter (paying based on total appearance across the grid).
 * </p>
 */
public final class Symbol {

    private final String id;
    private final String name;
    private final Map<Integer, Long> payouts;
    private final boolean isWild;
    private final boolean isScatter;

    /**
     * Full constructor with strict immutability and defensive copying.
     *
     * @param id        Unique identifier of the symbol (e.g., "WILD", "SEVEN").
     * @param name      Display name of the symbol (e.g., "Wild", "Red Seven").
     * @param payouts   Map of match counts (e.g. 3) to payout in credits.
     * @param isWild    Flag indicating if this symbol substitutes for other regular symbols.
     * @param isScatter Flag indicating if this symbol pays as a scatter anywhere on matrix.
     */
    public Symbol(String id, String name, Map<Integer, Long> payouts, boolean isWild, boolean isScatter) {
        this.id = Objects.requireNonNull(id, "Symbol ID cannot be null").trim();
        if (this.id.isEmpty()) {
            throw new IllegalArgumentException("Symbol ID cannot be empty");
        }
        this.name = (name != null && !name.isBlank()) ? name.trim() : this.id;
        this.payouts = (payouts != null) ? Collections.unmodifiableMap(new HashMap<>(payouts)) : Map.of();
        this.isWild = isWild;
        this.isScatter = isScatter;
    }

    /**
     * Convenience factory for a standard (regular) 3-of-a-kind paying symbol.
     *
     * <p>Deliberately does <b>not</b> guess Wild/Scatter semantics from the ID string —
     * game semantics belong to the math model (see {@code is_wild}/{@code is_scatter}
     * in the JSON schema), not to naming conventions. Use {@link #wild} or
     * {@link #scatter} to create special symbols explicitly.</p>
     */
    public static Symbol of(String id, String name, long payoutFor3) {
        return new Symbol(id, name, Map.of(3, payoutFor3), false, false);
    }

    /**
     * Factory for explicit Wild symbol.
     */
    public static Symbol wild(String id, String name, long payoutFor3) {
        return new Symbol(id, name, Map.of(3, payoutFor3), true, false);
    }

    /**
     * Factory for explicit Scatter symbol.
     */
    public static Symbol scatter(String id, String name, long payoutFor3) {
        return new Symbol(id, name, Map.of(3, payoutFor3), false, true);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Map<Integer, Long> getPayouts() {
        return payouts;
    }

    /**
     * Gets the payout for a specific number of matched symbols on an active payline.
     *
     * @param matchCount number of matching symbols (e.g., 3).
     * @return payout amount in credits, or 0 if no payout defined.
     */
    public long getPayout(int matchCount) {
        return payouts.getOrDefault(matchCount, 0L);
    }

    /**
     * Convenience accessor for standard 3-of-a-kind payout.
     *
     * @return payout for 3 matching symbols.
     */
    public long payoutFor3() {
        return getPayout(3);
    }

    public boolean isWild() {
        return isWild;
    }

    public boolean isScatter() {
        return isScatter;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Symbol symbol)) return false;
        return isWild == symbol.isWild
                && isScatter == symbol.isScatter
                && id.equals(symbol.id)
                && name.equals(symbol.name)
                && payouts.equals(symbol.payouts);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, payouts, isWild, isScatter);
    }

    @Override
    public String toString() {
        return String.format("Symbol[id='%s', name='%s', payout3=%d, wild=%b, scatter=%b]",
                id, name, payoutFor3(), isWild, isScatter);
    }
}
