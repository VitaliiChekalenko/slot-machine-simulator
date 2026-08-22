package com.rubyplay.slot.model;

/**
 * Immutable value object defining the grid dimensions (columns and rows) of a slot game.
 *
 * @param columns Number of columns (reels). Must be strictly positive.
 * @param rows    Number of rows (visible window height). Must be strictly positive.
 */
public record GridMatrix(int columns, int rows) {

    public GridMatrix {
        if (columns <= 0) {
            throw new IllegalArgumentException("Grid columns must be strictly positive: " + columns);
        }
        if (rows <= 0) {
            throw new IllegalArgumentException("Grid rows must be strictly positive: " + rows);
        }
    }

    /**
     * Standard 3x3 slot matrix factory.
     */
    public static GridMatrix standard3x3() {
        return new GridMatrix(3, 3);
    }

    /**
     * Total number of positions in the game matrix.
     */
    public int totalCells() {
        return columns * rows;
    }

    /**
     * Validates whether the given coordinate falls within the grid boundaries.
     *
     * @param coordinate position to check.
     * @return true if the coordinate is within matrix bounds.
     */
    public boolean contains(SlotCoordinate coordinate) {
        if (coordinate == null) {
            return false;
        }
        return contains(coordinate.column(), coordinate.row());
    }

    /**
     * Validates whether the given column and row indices fall within the grid boundaries.
     *
     * @param column column index (0-indexed).
     * @param row    row index (0-indexed).
     * @return true if within matrix bounds.
     */
    public boolean contains(int column, int row) {
        return column >= 0
                && column < columns
                && row >= 0 && row < rows;
    }

    @Override
    public String toString() {
        return String.format("%dx%d", columns, rows);
    }
}
