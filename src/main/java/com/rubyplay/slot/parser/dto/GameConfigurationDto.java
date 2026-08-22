package com.rubyplay.slot.parser.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Data Transfer Object for top-level game configuration in JSON.
 */
public record GameConfigurationDto(
        @JsonProperty("matrix") MatrixDto matrix,
        @JsonProperty("bet_cost") long betCost
) {
}
