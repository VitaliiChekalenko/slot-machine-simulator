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

    private static final Symbol WILD = Symbol.wild("WILD", "Wild Joker", 50);
    private static final Symbol SEVEN = Symbol.of("SEVEN", "Red Seven", 20);
    private static final Symbol BAR = Symbol.of("BAR", "Bar", 10);
    private static final Symbol CHERRY = Symbol.of("CHERRY", "Cherry", 5);
    private static final Symbol SCATTER = Symbol.scatter("SCA", "Scatter Star", 200);

    @Nested
    @DisplayName("SlotCoordinate Tests")
    class CoordinateTests {

        @ParameterizedTest(name = "Coordinate ({0}, {1}) should be valid")
        @CsvSource({
                "0, 0",
                "2, 1",
                "5, 10",
                "100, 200"
        })
        @DisplayName("Should create valid coordinate instances")
        void validCoordinates(int col, int row) {
            SlotCoordinate coord = SlotCoordinate.of(col, row);
            assertThat(coord.column()).isEqualTo(col);
            assertThat(coord.row()).isEqualTo(row);
            assertThat(coord.toString()).contains("col=" + col, "row=" + row);
        }

        @ParameterizedTest(name = "Coordinate ({0}, {1}) should throw IllegalArgumentException")
        @CsvSource({
                "-1, 0",
                "0, -1",
                "-5, -10"
        })
        @DisplayName("Should reject negative coordinate values")
        void negativeCoordinates(int col, int row) {
            assertThatThrownBy(() -> SlotCoordinate.of(col, row))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("cannot be negative");
        }
    }

    @Nested
    @DisplayName("Symbol Tests")
    class SymbolTests {

        @Test
        @DisplayName("Should correctly identify Wild, Scatter, and standard symbol properties")
        void symbolProperties() {
            assertThat(WILD.isWild()).isTrue();
            assertThat(WILD.isScatter()).isFalse();
            assertThat(WILD.getPayout(3)).isEqualTo(50);
            assertThat(WILD.payoutFor3()).isEqualTo(50);
            assertThat(WILD.getPayout(4)).isZero();

            assertThat(SEVEN.isWild()).isFalse();
            assertThat(SEVEN.isScatter()).isFalse();
            assertThat(SEVEN.getPayout(3)).isEqualTo(20);

            assertThat(SCATTER.isScatter()).isTrue();
            assertThat(SCATTER.isWild()).isFalse();
            assertThat(SCATTER.payoutFor3()).isEqualTo(200);
        }

        @Test
        @DisplayName("Should enforce immutability on payouts map")
        void immutablePayouts() {
            Map<Integer, Long> payouts = WILD.getPayouts();
            assertThatThrownBy(() -> payouts.put(4, 100L))
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        @DisplayName("Should reject invalid symbol ID")
        void invalidSymbolCreation() {
            assertThatThrownBy(() -> new Symbol(null, "Name", Map.of(), false, false))
                    .isInstanceOf(NullPointerException.class);

            assertThatThrownBy(() -> new Symbol("   ", "Name", Map.of(), false, false))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("GridMatrix Tests")
    class GridMatrixTests {

        @Test
        @DisplayName("Should correctly instantiate standard 3x3 matrix")
        void standardMatrix() {
            GridMatrix matrix = GridMatrix.standard3x3();
            assertThat(matrix.columns()).isEqualTo(3);
            assertThat(matrix.rows()).isEqualTo(3);
            assertThat(matrix.totalCells()).isEqualTo(9);
            assertThat(matrix.toString()).isEqualTo("3x3");
        }

        @ParameterizedTest(name = "Indices ({0}, {1}) containment on 3x3 matrix -> {2}")
        @CsvSource({
                "0, 0, true",
                "1, 1, true",
                "2, 2, true",
                "3, 0, false",
                "0, 3, false",
                "-1, 0, false",
                "0, -1, false"
        })
        @DisplayName("Should validate matrix boundary containment by indices")
        void containmentByIndices(int col, int row, boolean expected) {
            GridMatrix matrix = GridMatrix.standard3x3();
            assertThat(matrix.contains(col, row)).isEqualTo(expected);
        }

        @Test
        @DisplayName("Should validate matrix boundary containment by SlotCoordinate")
        void containmentByCoordinate() {
            GridMatrix matrix = GridMatrix.standard3x3();
            assertThat(matrix.contains(SlotCoordinate.of(0, 0))).isTrue();
            assertThat(matrix.contains(SlotCoordinate.of(2, 2))).isTrue();
            assertThat(matrix.contains(SlotCoordinate.of(1, 2))).isTrue();
            assertThat(matrix.contains(SlotCoordinate.of(3, 0))).isFalse();
            assertThat(matrix.contains(SlotCoordinate.of(0, 3))).isFalse();
            assertThat(matrix.contains((SlotCoordinate) null)).isFalse();
        }

        @ParameterizedTest(name = "Invalid dimensions ({0}, {1}) should throw IllegalArgumentException")
        @CsvSource({
                "0, 3",
                "3, 0",
                "-1, 3",
                "3, -1"
        })
        @DisplayName("Should reject non-positive matrix dimensions")
        void invalidDimensions(int cols, int rows) {
            assertThatThrownBy(() -> new GridMatrix(cols, rows))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("Reel Tests")
    class ReelTests {

        private final Reel reel = Reel.of(0, List.of(WILD, SEVEN, BAR, CHERRY));

        @Test
        @DisplayName("Should return correct strip size")
        void stripSize() {
            assertThat(reel.size()).isEqualTo(4);
            assertThat(reel.getReelIndex()).isZero();
        }

        @ParameterizedTest(name = "Index {0} should map to symbol index {1}")
        @CsvSource({
                "0, WILD",
                "1, SEVEN",
                "2, BAR",
                "3, CHERRY",
                "4, WILD",    // 4 mod 4 = 0
                "5, SEVEN",   // 5 mod 4 = 1
                "9, SEVEN",   // 9 mod 4 = 1
                "-1, CHERRY", // -1 mod 4 = 3
                "-4, WILD"    // -4 mod 4 = 0
        })
        @DisplayName("Should wrap cyclically for arbitrary indices")
        void cyclicWrapping(int index, String expectedSymbolId) {
            assertThat(reel.getSymbolAt(index).getId()).isEqualTo(expectedSymbolId);
        }

        @Test
        @DisplayName("Should extract correct contiguous visible window with wrapping")
        void windowExtraction() {
            // Stop at 3 (CHERRY) with 3 rows -> returns CHERRY (3), WILD (0), SEVEN (1)
            List<Symbol> window = reel.getWindow(3, 3);
            assertThat(window).containsExactly(CHERRY, WILD, SEVEN);
        }

        @Test
        @DisplayName("Should reject invalid reel strip parameters")
        void invalidReel() {
            assertThatThrownBy(() -> new Reel(0, List.of()))
                    .isInstanceOf(IllegalArgumentException.class);

            assertThatThrownBy(() -> new Reel(-1, List.of(WILD)))
                    .isInstanceOf(IllegalArgumentException.class);

            assertThatThrownBy(() -> reel.getWindow(0, 0))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("Payline Tests")
    class PaylineTests {

        private Payline createStandardTopRow() {
            return Payline.of(1, "Top Row",
                    SlotCoordinate.of(0, 0), SlotCoordinate.of(1, 0), SlotCoordinate.of(2, 0));
        }

        @Test
        @DisplayName("Should hold ordered coordinates and validate against grid matrix")
        void paylineProperties() {
            Payline payline = createStandardTopRow();

            assertThat(payline.getId()).isEqualTo(1);
            assertThat(payline.getName()).isEqualTo("Top Row");
            assertThat(payline.length()).isEqualTo(3);
            assertThat(payline.getPosition(0)).isEqualTo(SlotCoordinate.of(0, 0));
            assertThat(payline.getPosition(1)).isEqualTo(SlotCoordinate.of(1, 0));
            assertThat(payline.getPosition(2)).isEqualTo(SlotCoordinate.of(2, 0));

            assertThat(payline.isValidForMatrix(GridMatrix.standard3x3())).isTrue();
            assertThat(payline.isValidForMatrix(new GridMatrix(2, 2))).isFalse();
        }

        @Test
        @DisplayName("Should reject invalid payline configuration")
        void invalidPayline() {
            assertThatThrownBy(() -> new Payline(0, "Invalid", List.of(SlotCoordinate.of(0, 0))))
                    .isInstanceOf(IllegalArgumentException.class);

            assertThatThrownBy(() -> new Payline(1, "Empty", List.of()))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("Paytable Tests")
    class PaytableTests {

        private final Paytable paytable = Paytable.of(WILD, SEVEN, BAR, SCATTER);

        @Test
        @DisplayName("Should register symbols and support case-insensitive payout lookups")
        void paytableLookups() {
            assertThat(paytable.symbolCount()).isEqualTo(4);
            assertThat(paytable.getPayout("WILD", 3)).isEqualTo(50);
            assertThat(paytable.getPayout("seven", 3)).isEqualTo(20);
            assertThat(paytable.getPayout("BAR", 3)).isEqualTo(10);
            assertThat(paytable.getPayout("UNKNOWN", 3)).isZero();

            assertThat(paytable.findWildSymbol()).contains(WILD);
            assertThat(paytable.findScatterSymbol()).contains(SCATTER);
        }
    }

    @Nested
    @DisplayName("GridOutcome Tests")
    class GridOutcomeTests {

        @Test
        @DisplayName("Should build 2D grid matrix and format visual ASCII grid")
        void gridOutcomeProperties() {
            GridMatrix matrix = GridMatrix.standard3x3();
            Symbol[][] grid = new Symbol[][]{
                    {WILD, SEVEN, BAR},
                    {SEVEN, WILD, BAR},
                    {BAR, SEVEN, WILD}
            };
            int[] stops = new int[]{0, 5, 8};

            GridOutcome outcome = new GridOutcome(matrix, grid, stops);
            assertThat(outcome.getColumns()).isEqualTo(3);
            assertThat(outcome.getRows()).isEqualTo(3);
            assertThat(outcome.getSymbol(0, 0)).isEqualTo(WILD);
            assertThat(outcome.getSymbol(SlotCoordinate.of(1, 1))).isEqualTo(WILD);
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
            Reel r0 = Reel.of(0, List.of(WILD, SEVEN));
            Reel r1 = Reel.of(1, List.of(SEVEN, WILD));
            Reel r2 = Reel.of(2, List.of(WILD, SEVEN));

            Payline p1 = Payline.of(1, "Middle", SlotCoordinate.of(0, 1), SlotCoordinate.of(1, 1), SlotCoordinate.of(2, 1));

            GameConfiguration config = GameConfiguration.builder()
                    .matrix(3, 3)
                    .betCost(10)
                    .addSymbol(WILD)
                    .addSymbol(SEVEN)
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
            Reel r0 = Reel.of(0, List.of(WILD));

            // Reel count mismatch (1 reel for 3 columns)
            assertThatThrownBy(() -> GameConfiguration.builder()
                    .matrix(3, 3)
                    .betCost(10)
                    .addSymbol(WILD)
                    .addReelStrip(r0)
                    .build())
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Reel strips count 1 must match matrix columns 3");

            // Out-of-bounds payline
            Payline badPayline = Payline.of(1, "Out of bounds", SlotCoordinate.of(5, 5));
            assertThatThrownBy(() -> GameConfiguration.builder()
                    .matrix(3, 3)
                    .betCost(10)
                    .addSymbol(WILD)
                    .addPayline(badPayline)
                    .addReelStrip(r0)
                    .addReelStrip(Reel.of(1, List.of(WILD)))
                    .addReelStrip(Reel.of(2, List.of(WILD)))
                    .build())
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("contains coordinates out of matrix bounds");
        }
    }
}
