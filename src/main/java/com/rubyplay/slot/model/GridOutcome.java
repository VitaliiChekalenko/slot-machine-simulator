package com.rubyplay.slot.model;

import java.util.Arrays;
import java.util.Objects;

/**
 * Immutable value object representing a generated visible grid outcome from a slot spin.
 * <p>
 * Stored internally as a 2D array of {@link Symbol} instances indexed as {@code [column][row]}.
 * </p>
 */
public final class GridOutcome {

    private final GridMatrix matrix;
    private final Symbol[][] grid;
    private final int[] stopPositions;

    /**
     * Constructs a grid outcome with strict validation and defensive copying.
     *
     * @param matrix        Matrix dimension specification.
     * @param grid          2D array of symbols [columns][rows].
     * @param stopPositions The stop indices on each reel strip that produced this grid.
     */
    public GridOutcome(GridMatrix matrix, Symbol[][] grid, int[] stopPositions) {
        validateNullValues(matrix, grid, stopPositions);

        this.matrix = matrix;

        validateReelsLength(grid, stopPositions);

        this.grid = new Symbol[matrix.columns()][matrix.rows()];

        validateSymbols(matrix, grid);

        this.stopPositions = Arrays.copyOf(stopPositions, stopPositions.length);
    }

    /**
     * Validate symbols;
     */
    private void validateSymbols(GridMatrix matrix, Symbol[][] grid) {
        for (int c = 0; c < matrix.columns(); c++) {
            if (grid[c] == null || grid[c].length != matrix.rows()) {
                throw new IllegalArgumentException(
                        String.format("Column %d row count does not match matrix rows %d", c, matrix.rows()));
            }
            for (int r = 0; r < matrix.rows(); r++) {
                this.grid[c][r] = Objects.requireNonNull(grid[c][r],
                        String.format("Symbol at (col=%d, row=%d) cannot be null", c, r));
            }
        }
    }

    /**
     * Validate reels length.
     * @param grid .
     * @param stopPositions .
     */
    private void validateReelsLength(Symbol[][] grid, int[] stopPositions) {
        if (grid.length != matrix.columns()) {
            throw new IllegalArgumentException(
                    String.format("Grid column count %d does not match matrix columns %d",
                            grid.length, matrix.columns()));
        }
        if (stopPositions.length != matrix.columns()) {
            throw new IllegalArgumentException(
                    String.format("Stop positions count %d does not match matrix columns %d",
                            stopPositions.length, matrix.columns()));
        }
    }

    /**
     * Validate symbols
     * @param matrix .
     * @param grid .
     * @param stopPositions .
     */
    private void validateNullValues(GridMatrix matrix, Symbol[][] grid, int[] stopPositions) {
        Objects.requireNonNull(matrix, "Matrix dimensions cannot be null");
        Objects.requireNonNull(grid, "Grid cannot be null");
        Objects.requireNonNull(stopPositions, "Stop positions cannot be null");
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

    public Symbol getSymbol(int column, int row) {
        if (!matrix.contains(column, row)) {
            throw new IndexOutOfBoundsException(
                    String.format("Coordinate (col=%d, row=%d) is out of matrix bounds %s", column, row, matrix));
        }
        return grid[column][row];
    }

    public Symbol getSymbol(SlotCoordinate coordinate) {
        Objects.requireNonNull(coordinate, "Coordinate cannot be null");
        return getSymbol(coordinate.column(), coordinate.row());
    }

    public int[] getStopPositions() {
        return Arrays.copyOf(stopPositions, stopPositions.length);
    }

    public int getStopPosition(int column) {
        return stopPositions[column];
    }

    /**
     * Generates a clean ASCII landscape representation of the grid outcome.
     */
    public String toVisualGrid() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Grid %s (Stops: %s):%n", matrix, Arrays.toString(stopPositions)));
        for (int r = 0; r < matrix.rows(); r++) {
            sb.append("|");
            for (int c = 0; c < matrix.columns(); c++) {
                sb.append(String.format(" %-7s |", grid[c][r].getId()));
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GridOutcome that)) return false;
        return matrix.equals(that.matrix)
                && Arrays.deepEquals(grid, that.grid)
                && Arrays.equals(stopPositions, that.stopPositions);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(matrix);
        result = 31 * result + Arrays.deepHashCode(grid);
        result = 31 * result + Arrays.hashCode(stopPositions);
        return result;
    }

    @Override
    public String toString() {
        return toVisualGrid();
    }
}
