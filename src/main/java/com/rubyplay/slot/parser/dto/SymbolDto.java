package com.rubyplay.slot.parser.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

/**
 * Data Transfer Object for symbol definitions in JSON.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SymbolDto(
        @JsonProperty("id") String id,
        @JsonProperty("name") String name,
        @JsonProperty("payout_for_3") Long payoutFor3,
        @JsonProperty("payouts") Map<Integer, Long> payouts,
        @JsonProperty("is_wild") Boolean isWild,
        @JsonProperty("is_scatter") Boolean isScatter
) {
}
