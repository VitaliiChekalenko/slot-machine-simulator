package com.rubyplay.slot.parser;

import com.rubyplay.slot.model.GameConfiguration;
import com.rubyplay.slot.model.Symbol;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Math Model JSON Parser Specification Tests")
class MathModelParserTest {

    private MathModelParser parser;

    @BeforeEach
    void setUp() {
        parser = new MathModelParser();
    }

    @Test
    @DisplayName("Should successfully parse math_model.json resource")
    void parseMathModel() {
        GameConfiguration config = parser.parseFromResource("math_model.json");

        assertThat(config).isNotNull();
        assertThat(config.getColumns()).isEqualTo(3);
        assertThat(config.getRows()).isEqualTo(3);
        assertThat(config.getBetCost()).isEqualTo(10);

        assertThat(config.getSymbols()).hasSize(4);
        Symbol wild = config.getPaytable().getSymbol("WILD").orElseThrow();
        assertThat(wild.isWild()).isTrue();
        assertThat(wild.payoutFor3()).isEqualTo(50);

        Symbol seven = config.getPaytable().getSymbol("SEVEN").orElseThrow();
        assertThat(seven.isWild()).isFalse();
        assertThat(seven.payoutFor3()).isEqualTo(20);

        assertThat(config.getPaylines()).hasSize(5);
        assertThat(config.getPaylines().get(0).getName()).isEqualTo("Top Row");
        assertThat(config.getPaylines().get(4).getName()).isEqualTo("Diagonal Up");

        assertThat(config.getReelStrips()).hasSize(3);
        assertThat(config.getReelStrip(0).size()).isEqualTo(10);
        assertThat(config.getReelStrip(1).size()).isEqualTo(10);
        assertThat(config.getReelStrip(2).size()).isEqualTo(10);
        assertThat(config.getReelStrip(0).getSymbolAt(0).getId()).isEqualTo("WILD");
    }

    @Test
    @DisplayName("Should successfully parse full Excel 9-symbol rubyplay_math_model.json resource")
    void parseExcelMathModel() {
        GameConfiguration config = parser.parseFromResource("rubyplay_math_model.json");

        assertThat(config).isNotNull();
        assertThat(config.getColumns()).isEqualTo(3);
        assertThat(config.getRows()).isEqualTo(3);
        assertThat(config.getBetCost()).isEqualTo(10);

        assertThat(config.getSymbols()).hasSize(9);
        Symbol w1 = config.getPaytable().getSymbol("W1").orElseThrow();
        assertThat(w1.isWild()).isTrue();
        assertThat(w1.payoutFor3()).isEqualTo(2000);

        Symbol sca = config.getPaytable().getSymbol("SCA").orElseThrow();
        assertThat(sca.isScatter()).isTrue();
        assertThat(sca.payoutFor3()).isEqualTo(200);

        assertThat(config.getReelStrip(0).size()).isEqualTo(61);
        assertThat(config.getReelStrip(1).size()).isEqualTo(58);
        assertThat(config.getReelStrip(2).size()).isEqualTo(54);
    }

    @Test
    @DisplayName("Should parse inline JSON string correctly")
    void parseInlineJson() {
        String json = """
                {
                  "game_configuration": { "matrix": { "columns": 2, "rows": 2 }, "bet_cost": 5 },
                  "symbols": [
                    { "id": "A", "name": "Ace", "payout_for_3": 100 }
                  ],
                  "paylines": [
                    { "id": 1, "name": "Top", "positions": [ {"column": 0, "row": 0}, {"column": 1, "row": 0} ] }
                  ],
                  "reel_strips": {
                    "0": [ "A", "A" ],
                    "1": [ "A", "A" ]
                  }
                }
                """;

        GameConfiguration config = parser.parse(json);
        assertThat(config.getColumns()).isEqualTo(2);
        assertThat(config.getRows()).isEqualTo(2);
        assertThat(config.getBetCost()).isEqualTo(5);
        assertThat(config.getSymbols()).hasSize(1);
    }

    @Test
    @DisplayName("Should reject unknown symbol on reel strip")
    void rejectUnknownSymbolOnReel() {
        String badJson = """
                {
                  "game_configuration": { "matrix": { "columns": 1, "rows": 1 }, "bet_cost": 5 },
                  "symbols": [
                    { "id": "A", "name": "Ace", "payout_for_3": 100 }
                  ],
                  "paylines": [
                    { "id": 1, "name": "Top", "positions": [ {"column": 0, "row": 0} ] }
                  ],
                  "reel_strips": {
                    "0": [ "A", "UNKNOWN_SYM" ]
                  }
                }
                """;

        assertThatThrownBy(() -> parser.parse(badJson))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown symbol ID 'UNKNOWN_SYM'");
    }

    @Test
    @DisplayName("Should reject non-existent resource path")
    void rejectMissingResource() {
        assertThatThrownBy(() -> parser.parseFromResource("non_existent_file.json"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Resource not found on classpath");
    }
}
