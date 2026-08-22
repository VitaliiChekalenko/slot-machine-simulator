package com.rubyplay.slot.parser.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Data Transfer Object for payline definition in JSON.
 */
public record PaylineDto(
        @JsonProperty("id") int id,
        @JsonProperty("name") String name,
        @JsonProperty("positions") List<PositionDto> positions
) {
}
