package com.rubyplay.slot.engine;

import com.rubyplay.slot.model.GameConfiguration;
import com.rubyplay.slot.model.GridOutcome;
import com.rubyplay.slot.model.Reel;
import com.rubyplay.slot.model.Symbol;
import com.rubyplay.slot.rng.RandomNumberGenerator;

import java.util.Objects;

/**
 * Generates a visible grid {@link GridOutcome} for each spin by:
 * <ol>
 *   <li>Drawing a random stop position for each reel using the provided {@link RandomNumberGenerator}.</li>
 *   <li>Extracting the visible window (row count) of symbols from each reel strip.</li>
 *   <li>Assembling the 2D symbol matrix in {@code [column][row]} layout.</li>
 * </ol>
 *
 * <p><b>Zero-allocation hot path:</b> stop positions are written into a pre-allocated
 * caller-supplied {@code int[]} buffer so the high-performance simulation loop can
 * reuse the same array across millions of spins without GC pressure.</p>
 */
public final class ReelSpinner {

    private final GameConfiguration config;
    private final RandomNumberGenerator rng;

    /**
     * Constructs a {@link ReelSpinner} tied to a specific game configuration and RNG.
     *
     * @param config Validated, immutable game configuration (reels, matrix size).
     * @param rng    Random number generator used to select stop positions.
     */
    public ReelSpinner(GameConfiguration config, RandomNumberGenerator rng) {
        this.config = Objects.requireNonNull(config, "GameConfiguration cannot be null");
        this.rng    = Objects.requireNonNull(rng, "RandomNumberGenerator cannot be null");
    }

    /**
     * Performs a single spin and returns the resulting visible grid.
     * <p>
     * A fresh {@code int[]} stop-position buffer is allocated per call.
     * For high-throughput loops, prefer {@link #spin(int[])} with a reused buffer.
     * </p>
     *
     * @return The assembled {@link GridOutcome} for this spin.
     */
    public GridOutcome spin() {
        int columns = config.getColumns();
        int[] stops = new int[columns];
        return spin(stops);
    }

    /**
     * Performs a single spin, writing stop positions into the supplied buffer (zero-allocation path).
     *
     * @param stopBuffer Caller-provided array of length {@code columns}; values are overwritten.
     * @return The assembled {@link GridOutcome} for this spin.
     */
    public GridOutcome spin(int[] stopBuffer) {
        Objects.requireNonNull(stopBuffer, "Stop buffer cannot be null");
        int columns = config.getColumns();
        int rows    = config.getRows();

        if (stopBuffer.length < columns) {
            throw new IllegalArgumentException(
                    "Stop buffer length " + stopBuffer.length + " < required columns " + columns);
        }

        for (int col = 0; col < columns; col++) {
            int reelSize = config.getReelStrip(col).size();
            stopBuffer[col] = rng.nextInt(reelSize);
        }

        Symbol[][] grid = new Symbol[columns][rows];
        for (int col = 0; col < columns; col++) {
            Reel reel = config.getReelStrip(col);
            for (int row = 0; row < rows; row++) {
                grid[col][row] = reel.getSymbolAt(stopBuffer[col] + row);
            }
        }

        return new GridOutcome(config.getMatrix(), grid, stopBuffer);
    }
}
