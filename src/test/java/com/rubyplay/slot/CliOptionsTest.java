package com.rubyplay.slot;

import com.rubyplay.slot.SlotSimulatorApp.CliOptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * CLI argument parsing tests: defaults, numeric spellings, and every fail-fast branch.
 */
@DisplayName("CLI Options Parsing Tests")
class CliOptionsTest {

    @Test
    @DisplayName("No arguments yields documented defaults")
    void defaults() {
        CliOptions options = CliOptions.parse(new String[]{});
        assertThat(options.rounds()).isEqualTo(10_000_000L);
        assertThat(options.threads()).isEqualTo(Runtime.getRuntime().availableProcessors());
        assertThat(options.helpRequested()).isFalse();
    }

    @ParameterizedTest(name = "--rounds {0} parses to 5000000")
    @ValueSource(strings = {"5000000", "5_000_000", "5,000,000"})
    @DisplayName("Round count accepts plain, underscore and comma spellings")
    void roundsSpellings(String spelling) {
        CliOptions options = CliOptions.parse(new String[]{"--rounds", spelling});
        assertThat(options.rounds()).isEqualTo(5_000_000L);
    }

    @Test
    @DisplayName("All options combine")
    void allOptions() {
        CliOptions options = CliOptions.parse(
                new String[]{"--rounds", "1000", "--threads", "4", "--model", "custom.json"});
        assertThat(options.rounds()).isEqualTo(1000L);
        assertThat(options.threads()).isEqualTo(4);
        assertThat(options.model()).isEqualTo("custom.json");
    }

    @Test
    @DisplayName("--help and -h short-circuit parsing")
    void helpFlag() {
        assertThat(CliOptions.parse(new String[]{"--help"}).helpRequested()).isTrue();
        assertThat(CliOptions.parse(new String[]{"-h"}).helpRequested()).isTrue();
    }

    @Test
    @DisplayName("Unknown option fails fast with the offending token")
    void unknownOption() {
        assertThatThrownBy(() -> CliOptions.parse(new String[]{"--speed", "11"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("--speed");
    }

    @Test
    @DisplayName("Option without a value fails fast")
    void missingValue() {
        assertThatThrownBy(() -> CliOptions.parse(new String[]{"--rounds"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Missing value");
    }

    @Test
    @DisplayName("Non-numeric value fails fast")
    void nonNumericValue() {
        assertThatThrownBy(() -> CliOptions.parse(new String[]{"--rounds", "ten"}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not a number");
    }

    @ParameterizedTest(name = "rejects non-positive value: {0}")
    @ValueSource(strings = {"0", "-1", "-10000000"})
    @DisplayName("Zero or negative rounds/threads are rejected")
    void nonPositiveValues(String value) {
        assertThatThrownBy(() -> CliOptions.parse(new String[]{"--rounds", value}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CliOptions.parse(new String[]{"--threads", value}))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
