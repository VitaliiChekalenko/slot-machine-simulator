package com.rubyplay.slot.model;

import java.util.List;
import java.util.Objects;

/**
 * Immutable domain model representing a payline across the slot machine grid.
 * <p>
 * A payline is defined by an ordered sequence of {@link SlotCoordinate} positions on the grid.
 * </p>
 */
public final class Payline {

    private final int id;
    private final String name;
    private final List<SlotCoordinate> positions;

    public Payline(int id, String name, List<SlotCoordinate> positions) {
        this.id = validateNegativeId(id);
        this.name = validateName(name);
        this.positions = validatePosition(positions);
    }

    /**
     * Validate positions.
     * @param positions .
     * @return .
     */
    private List<SlotCoordinate> validatePosition(List<SlotCoordinate> positions) {
        Objects.requireNonNull(positions, "Payline positions list cannot be null");
        if (positions.isEmpty()) {
            throw new IllegalArgumentException("Payline must contain at least one position");
        }
        return List.copyOf(positions);
    }

    /**
     * Validate name.
     * @param name .
     * @return .
     */
    private String validateName(String name) {
        return (name != null && !name.isBlank()) ? name.trim() : "Payline " + id;
    }

    /**
     * Validate id.
     * @param id .
     * @return .
     */
    private int validateNegativeId(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("Payline ID must be positive: " + id);
        }

        return id;
    }

    public static Payline of(int id, String name, SlotCoordinate... positions) {
        return new Payline(id, name, List.of(positions));
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public List<SlotCoordinate> getPositions() {
        return positions;
    }

    public int length() {
        return positions.size();
    }

    public SlotCoordinate getPosition(int index) {
        return positions.get(index);
    }

    /**
     * Checks if all coordinates in this payline fit within the given grid matrix dimensions.
     */
    public boolean isValidForMatrix(GridMatrix matrix) {
        if (matrix == null) {
            return false;
        }
        for (SlotCoordinate pos : positions) {
            if (!matrix.contains(pos)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Payline payline)) return false;
        return id == payline.id && name.equals(payline.name) && positions.equals(payline.positions);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, positions);
    }

    @Override
    public String toString() {
        return String.format("Payline[id=%d, name='%s', len=%d, pos=%s]", id, name, positions.size(), positions);
    }
}
