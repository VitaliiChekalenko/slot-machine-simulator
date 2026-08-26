package com.rubyplay.slot.engine;

import com.rubyplay.slot.model.GameConfiguration;
import com.rubyplay.slot.model.GridMatrix;
import com.rubyplay.slot.model.GridOutcome;
import com.rubyplay.slot.model.Reel;
import com.rubyplay.slot.model.Symbol;
import com.rubyplay.slot.rng.RandomNumberGenerator;

import java.util.Objects;

/**
 * Generates the visible symbol window for each spin by drawing a random stop position
 * per reel and extracting {@code rows} consecutive symbols from each strip (cyclic).
 *
 * <p>Two usage tiers:</p>
 * <ul>
 *   <li>{@link #spin()} / {@link #spin(int[])} — convenience API returning an immutable
 *       {@link GridOutcome}; allocates per call. Use for single spins, demos, tests.</li>
 *   <li>{@link #spinInto(Symbol[][], int[])} — <b>true zero-allocation hot path</b>: writes
 *       both stop positions and window symbols into caller-owned reusable buffers.
 *       This is what the 10M-round simulation loop uses.</li>
 * </ul>
 *
 * <p>Reel references and strip lengths are cached in flat arrays at construction time,
 * so the hot path performs no {@code List.get} or size lookups per spin.</p>
 */
public final class ReelSpinner {

    private final GameConfiguration config;
    private final RandomNumberGenerator rng;

    // flat caches for the hot path — immutable after construction
    private final GridMatrix matrix;
    private final Reel[] reels;
    private final int[] reelSizes;
    private final int columns;
    private final int rows;

    /**
     * Constructs a {@link ReelSpinner} tied to a specific game configuration and RNG.
     *
     * @param config Validated, immutable game configuration (reels, matrix size).
     * @param rng    Random number generator used to select stop positions.
     */
    public ReelSpinner(GameConfiguration config, RandomNumberGenerator rng) {
        this.config = Objects.requireNonNull(config, "GameConfiguration cannot be null");
        this.rng    = Objects.requireNonNull(rng, "RandomNumberGenerator cannot be null");

        this.matrix  = config.getMatrix();
        this.columns = config.getColumns();
        this.rows    = config.getRows();
        this.reels     = new Reel[columns];
        this.reelSizes = new int[columns];
        for (int col = 0; col < columns; col++) {
            this.reels[col]     = config.getReelStrip(col);
            this.reelSizes[col] = this.reels[col].size();
        }
    }

    /**
     * Performs a single spin and returns the resulting visible grid.
     * <p>Allocates a fresh stop buffer per call — convenience path only.</p>
     *
     * @return The assembled immutable {@link GridOutcome} for this spin.
     */
    public GridOutcome spin() {
        return spin(new int[columns]);
    }

    /**
     * Performs a single spin, writing stop positions into the supplied buffer, and returns
     * an immutable {@link GridOutcome} (which defensively copies both grid and stops).
     *
     * @param stopBuffer Caller-provided array of length {@code >= columns}; values are overwritten.
     * @return The assembled {@link GridOutcome} for this spin.
     */
    public GridOutcome spin(int[] stopBuffer) {
        Symbol[][] grid = new Symbol[columns][rows];
        spinInto(grid, stopBuffer);
        return new GridOutcome(matrix, grid, stopBuffer);
    }

    /**
     * Zero-allocation spin: draws stop positions and fills the visible window directly
     * into caller-owned buffers. Nothing is allocated on this path.
     *
     * <p><b>Buffer ownership contract:</b> both buffers are overwritten and must not be
     * shared across threads while in use. One worker thread — one pair of buffers.</p>
     *
     * @param windowBuffer Reusable {@code [column][row]} buffer, dimensions {@code >= columns × rows}.
     * @param stopBuffer   Reusable stop-position buffer of length {@code >= columns}.
     */
    public void spinInto(Symbol[][] windowBuffer, int[] stopBuffer) {
        Objects.requireNonNull(windowBuffer, "Window buffer cannot be null");
        Objects.requireNonNull(stopBuffer, "Stop buffer cannot be null");
        if (stopBuffer.length < columns) {
            throw new IllegalArgumentException(
                    "Stop buffer length " + stopBuffer.length + " < required columns " + columns);
        }
        if (windowBuffer.length < columns) {
            throw new IllegalArgumentException(
                    "Window buffer column count " + windowBuffer.length + " < required columns " + columns);
        }

        for (int col = 0; col < columns; col++) {
            int stop = rng.nextInt(reelSizes[col]);
            stopBuffer[col] = stop;
            Reel reel = reels[col];
            Symbol[] windowColumn = windowBuffer[col];
            for (int row = 0; row < rows; row++) {
                windowColumn[row] = reel.getSymbolAt(stop + row);
            }
        }
    }
}
