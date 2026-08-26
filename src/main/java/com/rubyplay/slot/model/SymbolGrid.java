package com.rubyplay.slot.model;

/**
 * Minimal read-only view of a visible symbol window, indexed as {@code (column, row)}.
 *
 * <p>This abstraction lets the evaluation engine score any grid source through one code path:
 * the rich immutable {@link GridOutcome} (API, tests, single spins) and the allocation-free
 * reusable {@link ArraySymbolGrid} buffer used by the bulk simulation loop.</p>
 *
 * <p><b>Contract:</b> callers pass coordinates within the game matrix bounds; implementations
 * are not required to produce friendly error messages for out-of-range access.</p>
 */
public interface SymbolGrid {

    /**
     * Returns the symbol visible at the given grid cell.
     *
     * @param column 0-indexed column (reel) position.
     * @param row    0-indexed row position.
     * @return the symbol at that cell, never {@code null} for in-bounds coordinates.
     */
    Symbol symbolAt(int column, int row);
}
