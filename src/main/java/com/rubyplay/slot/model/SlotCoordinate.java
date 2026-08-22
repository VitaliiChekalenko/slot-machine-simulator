package com.rubyplay.slot.model;

/**
 * Immutable value object representing a 2D coordinate on the slot game matrix.
 *
 * @param column 0-indexed column (reel) position.
 * @param row    0-indexed row position.
 */
public record SlotCoordinate(int column, int row) {

    public SlotCoordinate {
        if (column < 0) {
            throw new IllegalArgumentException("Column index cannot be negative: " + column);
        }
        if (row < 0) {
            throw new IllegalArgumentException("Row index cannot be negative: " + row);
        }
    }

    /**
     * Static factory method for creating a {@link SlotCoordinate}.
     *
     * @param column 0-indexed column index.
     * @param row    0-indexed row index.
     * @return a new immutable {@link SlotCoordinate} instance.
     */
    public static SlotCoordinate of(int column, int row) {
        return new SlotCoordinate(column, row);
    }

    @Override
    public String toString() {
        return String.format("(col=%d, row=%d)", column, row);
    }
}
