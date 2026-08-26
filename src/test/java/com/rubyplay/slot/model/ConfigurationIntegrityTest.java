package com.rubyplay.slot.model;

import com.rubyplay.slot.parser.MathModelParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Fail-fast configuration integrity tests introduced by the second refactoring pass:
 * a malformed math model must be rejected loudly at load time, never absorbed silently.
 */
@DisplayName("Configuration Integrity (fail-fast) Tests")
class ConfigurationIntegrityTest {

    @Nested
    @DisplayName("Paytable rejects ambiguous configurations")
    class PaytableValidationTests {

        @Test
        @DisplayName("Duplicate symbol IDs (case-insensitive) are rejected")
        void duplicateIdsRejected() {
            Symbol a1 = Symbol.of("BAR", "Bar", 10L);
            Symbol a2 = Symbol.of("bar", "Bar Clone", 99L);

            assertThatThrownBy(() -> Paytable.of(a1, a2))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Duplicate symbol ID");
        }

        @Test
        @DisplayName("Two Wild symbols are rejected")
        void twoWildsRejected() {
            Symbol w1 = Symbol.wild("W1", "Wild One", 2000L);
            Symbol w2 = Symbol.wild("W2", "Wild Two", 1000L);

            assertThatThrownBy(() -> Paytable.of(w1, w2))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("exactly one Wild");
        }

        @Test
        @DisplayName("Two Scatter symbols are rejected")
        void twoScattersRejected() {
            Symbol s1 = Symbol.scatter("SCA", "Scatter", 200L);
            Symbol s2 = Symbol.scatter("SCB", "Scatter B", 100L);

            assertThatThrownBy(() -> Paytable.of(s1, s2))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("exactly one Scatter");
        }

        @Test
        @DisplayName("One wild + one scatter + regular symbols remain valid")
        void validMixAccepted() {
            Paytable paytable = Paytable.of(
                    Symbol.wild("W1", "Wild", 2000L),
                    Symbol.scatter("SCA", "Scatter", 200L),
                    Symbol.of("H1", "Seven", 800L));

            assertThat(paytable.findWildSymbol()).isPresent();
            assertThat(paytable.findScatterSymbol()).isPresent();
            assertThat(paytable.symbolCount()).isEqualTo(3);
        }
    }

    @Nested
    @DisplayName("Wild/Scatter semantics come from data, not naming")
    class SymbolSemanticsTests {

        @Test
        @DisplayName("Symbol.of no longer guesses Wild/Scatter from the ID string")
        void factoryDoesNotGuess() {
            assertThat(Symbol.of("WILD", "Suspicious Name", 50L).isWild()).isFalse();
            assertThat(Symbol.of("SCA", "Suspicious Name", 200L).isScatter()).isFalse();
        }

        @Test
        @DisplayName("Explicit JSON flags are authoritative for any symbol name")
        void explicitFlagsWin() {
            String json = """
                    {
                      "game_configuration": { "matrix": { "columns": 1, "rows": 1 }, "bet_cost": 10 },
                      "symbols": [
                        { "id": "JOKER",  "name": "Joker",  "payout_for_3": 100, "is_wild": true },
                        { "id": "BONUS",  "name": "Bonus",  "payout_for_3": 200, "is_scatter": true },
                        { "id": "WILD",   "name": "NotAWild", "payout_for_3": 5, "is_wild": false }
                      ],
                      "paylines": [
                        { "id": 1, "name": "Line", "positions": [ {"column": 0, "row": 0} ] }
                      ],
                      "reel_strips": { "0": [ "JOKER", "BONUS", "WILD" ] }
                    }
                    """;
            GameConfiguration config = new MathModelParser().parse(json);

            assertThat(config.getPaytable().getSymbol("JOKER").orElseThrow().isWild()).isTrue();
            assertThat(config.getPaytable().getSymbol("BONUS").orElseThrow().isScatter()).isTrue();
            // explicit is_wild=false OVERRIDES the legacy naming convention
            assertThat(config.getPaytable().getSymbol("WILD").orElseThrow().isWild()).isFalse();
        }

        @Test
        @DisplayName("Legacy models without flags still work via the documented naming fallback")
        void legacyNamingFallback() {
            String json = """
                    {
                      "game_configuration": { "matrix": { "columns": 1, "rows": 1 }, "bet_cost": 10 },
                      "symbols": [
                        { "id": "W1",  "name": "Wild",    "payout_for_3": 2000 },
                        { "id": "SCA", "name": "Scatter", "payout_for_3": 200 }
                      ],
                      "paylines": [
                        { "id": 1, "name": "Line", "positions": [ {"column": 0, "row": 0} ] }
                      ],
                      "reel_strips": { "0": [ "W1", "SCA" ] }
                    }
                    """;
            GameConfiguration config = new MathModelParser().parse(json);

            assertThat(config.getPaytable().getSymbol("W1").orElseThrow().isWild()).isTrue();
            assertThat(config.getPaytable().getSymbol("SCA").orElseThrow().isScatter()).isTrue();
        }

        @Test
        @DisplayName("Model with duplicate symbol IDs fails at load time with a clear message")
        void duplicateIdsInModelFailAtLoad() {
            String json = """
                    {
                      "game_configuration": { "matrix": { "columns": 1, "rows": 1 }, "bet_cost": 10 },
                      "symbols": [
                        { "id": "H1", "name": "Seven",     "payout_for_3": 800 },
                        { "id": "h1", "name": "Seven Dup", "payout_for_3": 1 }
                      ],
                      "paylines": [
                        { "id": 1, "name": "Line", "positions": [ {"column": 0, "row": 0} ] }
                      ],
                      "reel_strips": { "0": [ "H1" ] }
                    }
                    """;
            assertThatThrownBy(() -> new MathModelParser().parse(json))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Duplicate symbol ID");
        }
    }
}
