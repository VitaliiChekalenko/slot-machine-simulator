package com.rubyplay.slot.model;

import java.util.Objects;

/**
 * Zero-copy {@link SymbolGrid} view over a caller-owned {@code Symbol[column][row]} buffer.
 *
 * <p><b>Deliberately non-defensive.</b> Unlike {@link GridOutcome}, this class neither copies
 * nor validates the backing array — it exists precisely so the high-throughput simulation loop
 * can refill one buffer millions of times and evaluate it with zero per-spin allocations.</p>
 *
 * <p><b>Thread confinement contract:</b> an instance must be owned by a single worker thread
 * and never published while the buffer is being mutated. The simulation runner creates one
 * per worker, which satisfies this by construction.</p>
 */
public final class ArraySymbolGrid implements SymbolGrid {

    private final Symbol[][] buffer;

    /**
     * Wraps (does not copy) the given buffer.
     *
     * @param buffer Caller-owned window buffer laid out as {@code [column][row]}.
     */
    public ArraySymbolGrid(Symbol[][] buffer) {
        this.buffer = Objects.requireNonNull(buffer, "Buffer cannot be null");
    }

    @Override
    public Symbol symbolAt(int column, int row) {
        return buffer[column][row];
    }
}
