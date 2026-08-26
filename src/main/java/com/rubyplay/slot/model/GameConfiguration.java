package com.rubyplay.slot.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Immutable aggregate root representing the complete mathematical and physical configuration of a slot game.
 */
public final class GameConfiguration {

    private final GridMatrix matrix;
    private final long betCost;
    private final List<Symbol> symbols;
    private final List<Payline> paylines;
    private final List<Reel> reels;
    private final Paytable paytable;

    /**
     * Constructs an immutable game configuration with comprehensive integrity checks.
     *
     * @param matrix     Matrix dimensions (e.g. 3x3).
     * @param betCost    Cost per spin in credits (e.g. 10).
     * @param symbols    List of defined symbols.
     * @param paylines   List of evaluated paylines.
     * @param reels List of reel strips (one per column).
     */
    public GameConfiguration(GridMatrix matrix, long betCost,
            List<Symbol> symbols, List<Payline> paylines,
            List<Reel> reels) {

        validateData(matrix, betCost, symbols, paylines, reels);

        this.matrix = matrix;

        validatePaylines(paylines);

        this.betCost = betCost;
        this.symbols = List.copyOf(symbols);
        this.paytable = new Paytable(this.symbols);
        this.paylines = List.copyOf(paylines);
        this.reels = List.copyOf(reels);
    }

    public static Builder builder() {
        return new Builder();
    }

    public GridMatrix getMatrix() {
        return matrix;
    }

    public int getColumns() {
        return matrix.columns();
    }

    public int getRows() {
        return matrix.rows();
    }

    public long getBetCost() {
        return betCost;
    }

    public List<Symbol> getSymbols() {
        return symbols;
    }

    public List<Payline> getPaylines() {
        return paylines;
    }

    public List<Reel> getReelStrips() {
        return reels;
    }

    public Reel getReelStrip(int column) {
        return reels.get(column);
    }

    public Paytable getPaytable() {
        return paytable;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GameConfiguration that)) return false;
        return betCost == that.betCost
                && matrix.equals(that.matrix)
                && symbols.equals(that.symbols)
                && paylines.equals(that.paylines)
                && reels.equals(that.reels);
    }

    @Override
    public int hashCode() {
        return Objects.hash(matrix, betCost, symbols, paylines, reels);
    }

    @Override
    public String toString() {
        return String.format("GameConfiguration[matrix=%s, bet=%d, symbols=%d, paylines=%d, reels=%d]",
                matrix, betCost, symbols.size(), paylines.size(), reels.size());
    }

    /**
     * Fail-fast structural validation of all constructor inputs: null checks, positive bet,
     * non-empty symbols, and reel count matching the matrix column count.
     */
    private void validateData(GridMatrix matrix, long betCost,
                                List<Symbol> symbols, List<Payline> paylines,
                                List<Reel> reels) {
        if (matrix == null) {
            throw new NullPointerException("Matrix cannot be null");
        }
        if (betCost <= 0) {
            throw new IllegalArgumentException("Bet cost must be strictly positive: " + betCost);
        }
        if (symbols == null) {
            throw new NullPointerException("Symbols cannot be null");
        }
        if (symbols.isEmpty()) {
            throw new IllegalArgumentException("Game must define at least one symbol");
        }
        if (paylines == null) {
            throw new NullPointerException("Paylines cannot be null");
        }
        if (reels == null) {
            throw new NullPointerException("Reel strips cannot be null");
        }
        if (reels.size() != matrix.columns()) {
            throw new IllegalArgumentException(
                    String.format("Reel strips count %d must match matrix columns %d",
                            reels.size(), matrix.columns()));
        }
    }

    /**
     * Ensures every payline's coordinates fit inside the configured matrix bounds.
     */
    private void validatePaylines(List<Payline> paylines) {
        for (Payline payline : paylines) {
            if (!payline.isValidForMatrix(this.matrix)) {
                throw new IllegalArgumentException(
                        String.format("Payline '%s' contains coordinates out of matrix bounds %s",
                                payline.getName(), this.matrix));
            }
        }
    }

    /**
     *  Builder for {@link GameConfiguration}.
     */
    public static final class Builder {
        private GridMatrix matrix = GridMatrix.standard3x3();
        private long betCost = 10;
        private final List<Symbol> symbols = new ArrayList<>();
        private final List<Payline> paylines = new ArrayList<>();
        private final List<Reel> reels = new ArrayList<>();

        public Builder matrix(GridMatrix matrix) {
            this.matrix = matrix;
            return this;
        }

        public Builder matrix(int columns, int rows) {
            this.matrix = new GridMatrix(columns, rows);
            return this;
        }

        public Builder betCost(long betCost) {
            this.betCost = betCost;
            return this;
        }

        public Builder addSymbol(Symbol symbol) {
            this.symbols.add(symbol);
            return this;
        }

        public Builder symbols(List<Symbol> symbols) {
            this.symbols.clear();
            if (symbols != null) this.symbols.addAll(symbols);
            return this;
        }

        public Builder addPayline(Payline payline) {
            this.paylines.add(payline);
            return this;
        }

        public Builder paylines(List<Payline> paylines) {
            this.paylines.clear();
            if (paylines != null) this.paylines.addAll(paylines);
            return this;
        }

        public Builder addReelStrip(Reel reel) {
            this.reels.add(reel);
            return this;
        }

        public Builder reelStrips(List<Reel> reels) {
            this.reels.clear();
            if (reels != null) this.reels.addAll(reels);
            return this;
        }

        public GameConfiguration build() {
            return new GameConfiguration(matrix, betCost, symbols, paylines, reels);
        }
    }
}
