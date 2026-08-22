package com.rubyplay.slot.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Domain Models Specification Tests")
class DomainModelTest {

    @Nested
    @DisplayName("Coordinate Tests")
    class CoordinateTests {
        @ParameterizedTest
        @CsvSource({
                "2, 1",
                "0, 0",
                "5, 10",
                "6, 7"
        })
        @DisplayName("Valid Coordinates")
        void validCoordinates(int x, int y) {
            SlotCoordinate slot = SlotCoordinate.of(x, y);

            assertThat(slot.column()).isEqualTo(x);
            assertThat(slot.row()).isEqualTo(y);
            assertThat(slot.toString()).contains("col=" + x, "row=" + y);
        }

        @ParameterizedTest
        @CsvSource({
                "-1,  0, 'Column index cannot be negative'",
                " 0, -1, 'Row index cannot be negative'",
                "-5, -5, 'Column index cannot be negative'"
        })
        @DisplayName("Invalid Coordinates")
        void invalidCoordinates(int x, int y, String expectedMessage) {
            assertThatThrownBy(() -> SlotCoordinate.of(x, y))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining(expectedMessage);
        }
    }

    @Nested
    @DisplayName("Symbol Tests")
    class SymbolTests {
        @Test
        @DisplayName("Should correctly hold payouts, wild/scatter properties, and maintain immutability")
        void symbolPropertiesAndImmutability() {
            Symbol wild = Symbol.wild("WILD", "Wild Joker", 50);
            assertThat(wild.getId()).isEqualTo("WILD");
            assertThat(wild.getName()).isEqualTo("Wild Joker");
            assertThat(wild.isWild()).isTrue();
            assertThat(wild.isScatter()).isFalse();
            assertThat(wild.getPayout(3)).isEqualTo(50);
            assertThat(wild.payoutFor3()).isEqualTo(50);
            assertThat(wild.getPayout(4)).isZero();

            Symbol regular = Symbol.of("SEVEN", "Red Seven", 20);
            assertThat(regular.isWild()).isFalse();
            assertThat(regular.isScatter()).isFalse();
            assertThat(regular.getPayout(3)).isEqualTo(20);

            Symbol scatter = Symbol.scatter("SCA", "Scatter Star", 200);
            assertThat(scatter.isScatter()).isTrue();
            assertThat(scatter.isWild()).isFalse();
            assertThat(scatter.payoutFor3()).isEqualTo(200);
        }

        @Test
        @DisplayName("Should reject invalid symbol configuration")
        void invalidSymbolCreation() {
            assertThatThrownBy(() -> new Symbol(null, "Name", Map.of(), false, false))
                    .isInstanceOf(NullPointerException.class);

            assertThatThrownBy(() -> new Symbol(" ", "Name", Map.of(), false, false))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("GridMatrix Tests")
    class GridMatrixTests {
        @Test
        @DisplayName("Should validate dimensions and coordinate bounds")
        void gridMatrixValidation() {
            GridMatrix matrix = GridMatrix.standard3x3();
            assertThat(matrix.columns()).isEqualTo(3);
            assertThat(matrix.rows()).isEqualTo(3);
            assertThat(matrix.totalCells()).isEqualTo(9);

            assertThat(matrix.contains(0, 0)).isTrue();
            assertThat(matrix.contains(2, 2)).isTrue();
            assertThat(matrix.contains(3, 0)).isFalse();
            assertThat(matrix.contains(0, 3)).isFalse();
            assertThat(matrix.contains(-1, 0)).isFalse();

            assertThat(matrix.contains(SlotCoordinate.of(1, 1))).isTrue();
            assertThat(matrix.contains(null)).isFalse();
        }

        @Test
        @DisplayName("Should validate incorrect coordinate values.")
        void gridMatrixThrowException() {
            assertThatThrownBy(() -> new GridMatrix(0, 3))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new GridMatrix(3, -1))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("Reels Tests")
    class ReelTests {
        @Test
        @DisplayName("Should wrap cyclically for arbitrary indices and provide correct window")
        void cyclicWrapping() {
            Symbol s0 = Symbol.of("WILD", "Wild", 50);
            Symbol s1 = Symbol.of("SEVEN", "Seven", 20);
            Symbol s2 = Symbol.of("BAR", "Bar", 10);
            Symbol s3 = Symbol.of("CHERRY", "Cherry", 5);

            Reel reel = Reel.of(0, List.of(s0, s1, s2, s3));
            assertThat(reel.size()).isEqualTo(4);

            assertThat(reel.getSymbolAt(0)).isEqualTo(s0);
            assertThat(reel.getSymbolAt(3)).isEqualTo(s3);

            assertThat(reel.getSymbolAt(4)).isEqualTo(s0);
            assertThat(reel.getSymbolAt(5)).isEqualTo(s1);
            assertThat(reel.getSymbolAt(9)).isEqualTo(s1);

            assertThat(reel.getSymbolAt(-1)).isEqualTo(s3);
            assertThat(reel.getSymbolAt(-4)).isEqualTo(s0);
        }

        @Test
        @DisplayName("Window extraction.")
        void WindowExtraction() {
            Symbol s0 = Symbol.of("WILD", "Wild", 100);
            Symbol s1 = Symbol.of("SEVEN", "Seven", 50);
            Symbol s2 = Symbol.of("BAR", "Bar", 20);
            Symbol s3 = Symbol.of("CHERRY", "Cherry", 10);
            Reel reel = Reel.of(0, List.of(s0, s1, s2, s3));

            List<Symbol> window = reel.getWindow(3, 3);
            assertThat(window).containsExactly(s3, s0, s1);
        }

        @Test
        @DisplayName("Should reject empty or null symbols list")
        void invalidReelStrip() {
            assertThatThrownBy(() -> new Reel(0, List.of()))
                    .isInstanceOf(IllegalArgumentException.class);

            assertThatThrownBy(() -> new Reel(-1, List.of(Symbol.of("A", "A", 10))))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("Payline Tests")
    class PaylineTests {
        @Test
        @DisplayName("Should hold ordered coordinates and validate against grid matrix")
        void paylineValidation() {
            Payline payline = createPayline();

            assertThat(payline.getId()).isEqualTo(1);
            assertThat(payline.getName()).isEqualTo("Top Row");
            assertThat(payline.length()).isEqualTo(3);
            assertThat(payline.getPosition(1)).isEqualTo(SlotCoordinate.of(1, 0));
        }

        @Test
        @DisplayName("")
        void paylineMatrixValidation() {
            Payline payline = createPayline();

            GridMatrix matrix3x3 = GridMatrix.standard3x3();
            assertThat(payline.isValidForMatrix(matrix3x3)).isTrue();

            GridMatrix matrix2x2 = new GridMatrix(2, 2);
            assertThat(payline.isValidForMatrix(matrix2x2)).isFalse();
        }

        private Payline createPayline() {
            return Payline.of(1, "Top Row",
                    SlotCoordinate.of(0, 0),
                    SlotCoordinate.of(1, 0),
                    SlotCoordinate.of(2, 0));
        }
    }

    @Nested
    @DisplayName("Paytable Tests")
    class PaytableTests {
        @Test
        @DisplayName("Should register symbols and support case-insensitive payout lookups")
        void paytableLookups() {
            Symbol wild = Symbol.wild("WILD", "Wild", 50);
            Symbol seven = Symbol.of("SEVEN", "Seven", 20);
            Symbol bar = Symbol.of("BAR", "Bar", 10);
            Symbol scatter = Symbol.scatter("SCA", "Scatter", 200);

            Paytable paytable = Paytable.of(wild, seven, bar, scatter);

            assertThat(paytable.symbolCount()).isEqualTo(4);
            assertThat(paytable.getPayout("WILD", 3)).isEqualTo(50);
            assertThat(paytable.getPayout("seven", 3)).isEqualTo(20);
            assertThat(paytable.getPayout("BAR", 3)).isEqualTo(10);
            assertThat(paytable.getPayout("UNKNOWN", 3)).isZero();

            assertThat(paytable.findWildSymbol()).contains(wild);
            assertThat(paytable.findScatterSymbol()).contains(scatter);
        }
    }

    @Nested
    @DisplayName("GridOutcome Tests")
    class GridOutcomeTests {
        @Test
        @DisplayName("Should build 2D grid matrix and format visual ASCII grid")
        void gridOutcomeVisualFormatting() {
            GridMatrix matrix = GridMatrix.standard3x3();
            Symbol w = Symbol.wild("WILD", "Wild", 50);
            Symbol s = Symbol.of("SEVEN", "Seven", 20);
            Symbol b = Symbol.of("BAR", "Bar", 10);

            Symbol[][] grid = new Symbol[][]{
                    {w, s, b},
                    {s, w, b},
                    {b, s, w}
            };
            int[] stops = new int[]{0, 5, 8};

            GridOutcome outcome = new GridOutcome(matrix, grid, stops);
            assertThat(outcome.getColumns()).isEqualTo(3);
            assertThat(outcome.getRows()).isEqualTo(3);
            assertThat(outcome.getSymbol(0, 0)).isEqualTo(w);
            assertThat(outcome.getSymbol(SlotCoordinate.of(1, 1))).isEqualTo(w);
            assertThat(outcome.getStopPosition(2)).isEqualTo(8);

            String visual = outcome.toVisualGrid();
            assertThat(visual).contains("WILD", "SEVEN", "BAR");
        }
    }

    @Nested
    @DisplayName("GameConfiguration Tests")
    class GameConfigurationTests {
        @Test
        @DisplayName("Should successfully construct complete configuration via Builder")
        void buildCompleteConfiguration() {
            Symbol w = Symbol.wild("WILD", "Wild", 50);
            Symbol s = Symbol.of("SEVEN", "Seven", 20);

            Reel r0 = Reel.of(0, List.of(w, s));
            Reel r1 = Reel.of(1, List.of(s, w));
            Reel r2 = Reel.of(2, List.of(w, s));

            Payline p1 = Payline.of(1, "Middle", SlotCoordinate.of(0, 1), SlotCoordinate.of(1, 1), SlotCoordinate.of(2, 1));

            GameConfiguration config = GameConfiguration.builder()
                    .matrix(3, 3)
                    .betCost(10)
                    .addSymbol(w)
                    .addSymbol(s)
                    .addPayline(p1)
                    .addReelStrip(r0)
                    .addReelStrip(r1)
                    .addReelStrip(r2)
                    .build();

            assertThat(config.getColumns()).isEqualTo(3);
            assertThat(config.getRows()).isEqualTo(3);
            assertThat(config.getBetCost()).isEqualTo(10);
            assertThat(config.getSymbols()).hasSize(2);
            assertThat(config.getPaylines()).hasSize(1);
            assertThat(config.getReelStrips()).hasSize(3);
            assertThat(config.getPaytable().getPayout("WILD", 3)).isEqualTo(50);
        }

        @Test
        @DisplayName("Should reject mismatched reel count or out-of-bounds paylines")
        void invalidGameConfigurations() {
            Symbol w = Symbol.wild("WILD", "Wild", 50);
            Reel r0 = Reel.of(0, List.of(w));

            assertThatThrownBy(() -> GameConfiguration.builder()
                    .matrix(3, 3)
                    .betCost(10)
                    .addSymbol(w)
                    .addReelStrip(r0)
                    .build())
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Reel strips count 1 must match matrix columns 3");

            Payline badPayline = Payline.of(1, "Billy", SlotCoordinate.of(5, 5));
            assertThatThrownBy(() -> GameConfiguration.builder()
                    .matrix(3, 3)
                    .betCost(10)
                    .addSymbol(w)
                    .addPayline(badPayline)
                    .addReelStrip(r0)
                    .addReelStrip(Reel.of(1, List.of(w)))
                    .addReelStrip(Reel.of(2, List.of(w)))
                    .build())
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("contains coordinates out of matrix bounds");
        }
    }
}
