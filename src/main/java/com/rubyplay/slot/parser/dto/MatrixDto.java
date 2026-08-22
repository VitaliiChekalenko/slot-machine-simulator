package com.rubyplay.slot.parser.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Data Transfer Object for matrix configuration in JSON.
 */
public record MatrixDto(
        @JsonProperty("columns") int columns,
        @JsonProperty("rows") int rows
) {
}
