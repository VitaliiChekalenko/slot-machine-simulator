package com.rubyplay.slot.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable domain model representing a physical or virtual reel strip of symbols.
 * <p>
 * Reel strips are circular (cyclic). Accessing symbols beyond the strip's length wraps around
 * automatically using modular arithmetic.
 * </p>
 */
public final class Reel {

    private final int reelIndex;
    private final List<Symbol> symbols;
    private final Symbol[] symbolArray;

    /**
     * Constructs an immutable reel strip.
     *
     * @param reelIndex 0-indexed column position of this reel strip.
     * @param symbols   Ordered list of symbols defining the strip sequence.
     */
    public Reel(int reelIndex, List<Symbol> symbols) {
        if (reelIndex < 0) {
            throw new IllegalArgumentException("Reel index cannot be negative: " + reelIndex);
        }
        this.reelIndex = reelIndex;
        Objects.requireNonNull(symbols, "Symbols list cannot be null");
        if (symbols.isEmpty()) {
            throw new IllegalArgumentException("Reel strip must contain at least one symbol");
        }
        for (Symbol symbol : symbols) {
            Objects.requireNonNull(symbol, "Reel strip cannot contain null symbols");
        }
        this.symbols = List.copyOf(symbols);
        this.symbolArray = this.symbols.toArray(new Symbol[0]);
    }

    public static Reel of(int reelIndex, List<Symbol> symbols) {
        return new Reel(reelIndex, symbols);
    }

    public int getReelIndex() {
        return reelIndex;
    }

    public List<Symbol> getSymbols() {
        return symbols;
    }

    public int size() {
        return symbolArray.length;
    }

    /**
     * Retrieves the symbol at a given position on the strip, supporting cyclic wrapping.
     *
     * @param index Stop index (can be any integer, positive or negative).
     * @return The symbol located at the wrapped index.
     */
    public Symbol getSymbolAt(int index) {
        int normalizedIndex = Math.floorMod(index, symbolArray.length);
        return symbolArray[normalizedIndex];
    }

    /**
     * Extracts a contiguous window of symbols starting from {@code stopIndex} for {@code rowCount} rows.
     *
     * @param stopIndex Starting index on the reel strip.
     * @param rowCount  Number of rows to display in the visible window.
     * @return List of symbols visible in this reel's column window.
     */
    public List<Symbol> getWindow(int stopIndex, int rowCount) {
        if (rowCount <= 0) {
            throw new IllegalArgumentException("Row count must be strictly positive: " + rowCount);
        }
        List<Symbol> window = new ArrayList<>(rowCount);
        for (int row = 0; row < rowCount; row++) {
            window.add(getSymbolAt(stopIndex + row));
        }
        return Collections.unmodifiableList(window);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Reel reel)) return false;
        return reelIndex == reel.reelIndex && symbols.equals(reel.symbols);
    }

    @Override
    public int hashCode() {
        return Objects.hash(reelIndex, symbols);
    }

    @Override
    public String toString() {
        return String.format("ReelStrip[index=%d, length=%d]", reelIndex, symbolArray.length);
    }
}
