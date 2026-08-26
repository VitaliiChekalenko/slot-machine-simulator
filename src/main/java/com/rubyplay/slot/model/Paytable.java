package com.rubyplay.slot.model;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable lookup table and registry for symbols and their payout rules.
 */
public final class Paytable {

    private final Map<String, Symbol> symbolRegistry;
    private final Symbol wildSymbol;
    private final Symbol scatterSymbol;

    /**
     * Constructs a paytable from a collection of symbols with fail-fast configuration checks.
     *
     * @param symbols Registered symbols.
     */
    public Paytable(Collection<Symbol> symbols) {
        Objects.requireNonNull(symbols, "Symbols collection cannot be null");
        if (symbols.isEmpty()) {
            throw new IllegalArgumentException("Paytable must contain at least one symbol");
        }
        Map<String, Symbol> map = new HashMap<>();
        Symbol wild = null;
        Symbol scatter = null;

        for (Symbol symbol : symbols) {
            Objects.requireNonNull(symbol, "Symbol in paytable cannot be null");
            Symbol previous = map.put(symbol.getId().toUpperCase(), symbol);
            if (previous != null) {
                throw new IllegalArgumentException(
                        "Duplicate symbol ID in paytable (case-insensitive): " + symbol.getId());
            }
            if (symbol.isWild()) {
                if (wild != null) {
                    throw new IllegalArgumentException(
                            "Paytable supports exactly one Wild symbol, found both '"
                                    + wild.getId() + "' and '" + symbol.getId() + "'");
                }
                wild = symbol;
            }
            if (symbol.isScatter()) {
                if (scatter != null) {
                    throw new IllegalArgumentException(
                            "Paytable supports exactly one Scatter symbol, found both '"
                                    + scatter.getId() + "' and '" + symbol.getId() + "'");
                }
                scatter = symbol;
            }
        }
        this.symbolRegistry = Collections.unmodifiableMap(map);
        this.wildSymbol = wild;
        this.scatterSymbol = scatter;
    }

    public static Paytable of(Symbol... symbols) {
        return new Paytable(Arrays.asList(symbols));
    }

    public static Paytable of(Collection<Symbol> symbols) {
        return new Paytable(symbols);
    }

    /**
     * Finds a symbol by ID (case-insensitive).
     */
    public Optional<Symbol> getSymbol(String id) {
        if (id == null) return Optional.empty();
        return Optional.ofNullable(symbolRegistry.get(id.toUpperCase()));
    }

    /**
     * Retrieves the payout for a symbol ID and match count.
     */
    public long getPayout(String id, int matchCount) {
        return getSymbol(id).map(s -> s.getPayout(matchCount)).orElse(0L);
    }

    /**
     * Retrieves the payout for a symbol instance and match count.
     */
    public long getPayout(Symbol symbol, int matchCount) {
        if (symbol == null) return 0L;
        return symbol.getPayout(matchCount);
    }

    public Collection<Symbol> getSymbols() {
        return symbolRegistry.values();
    }

    public Optional<Symbol> findWildSymbol() {
        return Optional.ofNullable(wildSymbol);
    }

    public Optional<Symbol> findScatterSymbol() {
        return Optional.ofNullable(scatterSymbol);
    }

    public int symbolCount() {
        return symbolRegistry.size();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Paytable paytable)) return false;
        return symbolRegistry.equals(paytable.symbolRegistry);
    }

    @Override
    public int hashCode() {
        return Objects.hash(symbolRegistry);
    }

    @Override
    public String toString() {
        return "Paytable" + symbolRegistry.values();
    }
}
