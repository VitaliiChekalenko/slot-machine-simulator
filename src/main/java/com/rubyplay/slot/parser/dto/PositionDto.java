package com.rubyplay.slot.parser.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Data Transfer Object for grid coordinate position in JSON.
 */
public record PositionDto(
        @JsonProperty("column") int column,
        @JsonProperty("row") int row
) {
}
