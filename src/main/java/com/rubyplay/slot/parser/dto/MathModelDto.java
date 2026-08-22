package com.rubyplay.slot.parser.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;

/**
 * Root Data Transfer Object representing the complete math_model.json schema.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MathModelDto(
        @JsonProperty("game_configuration") GameConfigurationDto gameConfiguration,
        @JsonProperty("symbols") List<SymbolDto> symbols,
        @JsonProperty("paylines") List<PaylineDto> paylines,
        @JsonProperty("reel_strips") Map<String, List<String>> reelStrips
) {
}
