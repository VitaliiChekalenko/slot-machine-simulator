package com.rubyplay.slot.engine;

import com.rubyplay.slot.model.GameConfiguration;
import com.rubyplay.slot.model.GridOutcome;
import com.rubyplay.slot.model.GridMatrix;
import com.rubyplay.slot.model.Payline;
import com.rubyplay.slot.model.Reel;
import com.rubyplay.slot.model.SlotCoordinate;
import com.rubyplay.slot.model.Symbol;
import com.rubyplay.slot.rng.DeterministicRng;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Comprehensive unit tests for Phase 3: Core Spin & Evaluation Logic.
 *
 * <p>Test strategy:
 * <ul>
 *   <li>Uses {@link DeterministicRng} so stop positions are fully predictable.</li>
 *   <li>Covers: non-winning spins, single-line wins, multi-line wins,
 *       scatter triggers, Wild substitution, all-Wild reels, and edge cases.</li>
 * </ul>
 * </p>
 */
@DisplayName("Spin Evaluation Engine Specification Tests")
class SpinEvaluationEngineTest {

    private static final Symbol WILD    = Symbol.wild("WILD",   "Wild",    50L);
    private static final Symbol SEVEN   = Symbol.of("SEVEN",   "Seven",   20L);
    private static final Symbol BAR     = Symbol.of("BAR",     "Bar",     10L);
    private static final Symbol CHERRY  = Symbol.of("CHERRY",  "Cherry",   5L);
    private static final Symbol SCATTER = Symbol.scatter("SCA","Scatter", 200L);

    /**
     * Builds a fully specified 3×3 GameConfiguration.
     * Each reel strip is explicitly provided so tests have deterministic control.
     *
     * @param r0 Symbols on reel 0 (column 0).
     * @param r1 Symbols on reel 1 (column 1).
     * @param r2 Symbols on reel 2 (column 2).
     * @return Immutable {@link GameConfiguration}.
     */
    private GameConfiguration buildConfig(List<Symbol> r0, List<Symbol> r1, List<Symbol> r2) {
        return buildConfig(r0, r1, r2, standardPaylines());
    }

    private GameConfiguration buildConfig(
            List<Symbol> r0, List<Symbol> r1, List<Symbol> r2,
            List<Payline> paylines) {

        GameConfiguration.Builder builder = GameConfiguration.builder()
                .matrix(3, 3)
                .betCost(10)
                .addSymbol(WILD)
                .addSymbol(SEVEN)
                .addSymbol(BAR)
                .addSymbol(CHERRY)
                .addSymbol(SCATTER)
                .addReelStrip(Reel.of(0, r0))
                .addReelStrip(Reel.of(1, r1))
                .addReelStrip(Reel.of(2, r2));

        for (Payline p : paylines) {
            builder.addPayline(p);
        }
        return builder.build();
    }

    /**
     * 5 standard paylines for a 3×3 grid (top, middle, bottom, diagonal-down, diagonal-up).
     */
    private List<Payline> standardPaylines() {
        return List.of(
            Payline.of(1, "Top Row",
                    SlotCoordinate.of(0, 0), SlotCoordinate.of(1, 0), SlotCoordinate.of(2, 0)),
            Payline.of(2, "Middle Row",
                    SlotCoordinate.of(0, 1), SlotCoordinate.of(1, 1), SlotCoordinate.of(2, 1)),
            Payline.of(3, "Bottom Row",
                    SlotCoordinate.of(0, 2), SlotCoordinate.of(1, 2), SlotCoordinate.of(2, 2)),
            Payline.of(4, "Diagonal Down",
                    SlotCoordinate.of(0, 0), SlotCoordinate.of(1, 1), SlotCoordinate.of(2, 2)),
            Payline.of(5, "Diagonal Up",
                    SlotCoordinate.of(0, 2), SlotCoordinate.of(1, 1), SlotCoordinate.of(2, 0))
        );
    }

    /**
     * Builds a fixed grid outcome with stop positions all = 0.
     * <p>The grid is arranged so row 0 = index 0, row 1 = index 1, row 2 = index 2 on each reel.</p>
     *
     * @param col0symbols 3-element array: [row0, row1, row2] for column 0
     * @param col1symbols 3-element array: [row0, row1, row2] for column 1
     * @param col2symbols 3-element array: [row0, row1, row2] for column 2
     */
    private GridOutcome buildGrid(Symbol[] col0symbols, Symbol[] col1symbols, Symbol[] col2symbols) {
        GridMatrix matrix = GridMatrix.standard3x3();
        Symbol[][] grid = {col0symbols, col1symbols, col2symbols};
        int[] stops = {0, 0, 0};
        return new GridOutcome(matrix, grid, stops);
    }

    @Nested
    @DisplayName("ReelSpinner Tests")
    class ReelSpinnerTests {

        private GameConfiguration config;
        private ReelSpinner spinner;

        @BeforeEach
        void setUp() {
            List<Symbol> strip = List.of(SEVEN, BAR, CHERRY);
            config  = buildConfig(strip, strip, strip);
            spinner = new ReelSpinner(config, new DeterministicRng(0, 1, 2));
        }

        @Test
        @DisplayName("Should produce a GridOutcome with the correct matrix dimensions")
        void spinProducesCorrectDimensions() {
            GridOutcome outcome = spinner.spin();
            assertThat(outcome.getColumns()).isEqualTo(3);
            assertThat(outcome.getRows()).isEqualTo(3);
        }

        @Test
        @DisplayName("Should place symbols according to deterministic stop positions")
        void deterministicStopPositions() {
            GridOutcome outcome = spinner.spin();
            assertThat(outcome.getSymbol(0, 0)).isEqualTo(SEVEN);
            assertThat(outcome.getSymbol(0, 1)).isEqualTo(BAR);
            assertThat(outcome.getSymbol(1, 0)).isEqualTo(BAR);
            assertThat(outcome.getSymbol(2, 0)).isEqualTo(CHERRY);
        }

        @Test
        @DisplayName("Should record stop positions into provided buffer (zero-allocation path)")
        void spinWithStopBuffer() {
            int[] buffer = new int[3];
            spinner.spin(buffer);
            assertThat(buffer).containsExactly(0, 1, 2);
        }

        @Test
        @DisplayName("Should reject null stop buffer")
        void nullStopBufferThrows() {
            assertThatThrownBy(() -> spinner.spin(null))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should reject undersized stop buffer")
        void undersizedStopBufferThrows() {
            assertThatThrownBy(() -> spinner.spin(new int[1]))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Stop buffer length");
        }
    }

    @Nested
    @DisplayName("Evaluation: Non-Winning Spins")
    class NonWinningSpinTests {

        @Test
        @DisplayName("Should return zero win when no payline matches")
        void noWin() {
            GridOutcome outcome = buildGrid(
                    new Symbol[]{SEVEN,  BAR,    CHERRY},
                    new Symbol[]{BAR,    CHERRY, SEVEN},
                    new Symbol[]{BAR,    SEVEN,  CHERRY}
            );
            GameConfiguration config = buildConfig(
                    List.of(SEVEN, BAR, CHERRY),
                    List.of(BAR, CHERRY, SEVEN),
                    List.of(BAR, SEVEN, CHERRY)
            );
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);
            SpinResult result = engine.evaluate(outcome);

            assertThat(result.totalWin()).isZero();
            assertThat(result.lineWins()).isEmpty();
            assertThat(result.isWin()).isFalse();
            assertThat(result.scatterCount()).isZero();
        }
    }

    @Nested
    @DisplayName("Evaluation: Single Payline Win")
    class SingleLineWinTests {

        @Test
        @DisplayName("Should detect 3-of-a-kind SEVEN on top row (payline 1)")
        void threeOfAKindTopRow() {
            GridOutcome outcome = buildGrid(
                    new Symbol[]{SEVEN, BAR,   CHERRY},
                    new Symbol[]{SEVEN, CHERRY, BAR},
                    new Symbol[]{SEVEN, BAR,   CHERRY}
            );
            GameConfiguration config = buildConfig(
                    List.of(SEVEN, BAR, CHERRY),
                    List.of(SEVEN, CHERRY, BAR),
                    List.of(SEVEN, BAR, CHERRY)
            );
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);
            SpinResult result = engine.evaluate(outcome);

            assertThat(result.totalWin()).isEqualTo(20L);
            assertThat(result.lineWins()).hasSize(1);
            PaylineWin win = result.lineWins().get(0);
            assertThat(win.paylineId()).isEqualTo(1);
            assertThat(win.paylineName()).isEqualTo("Top Row");
            assertThat(win.winningSymbol()).isEqualTo(SEVEN);
            assertThat(win.matchCount()).isEqualTo(3);
            assertThat(win.winAmount()).isEqualTo(20L);
        }

        @Test
        @DisplayName("Should detect 3-of-a-kind BAR on middle row (payline 2)")
        void threeOfAKindMiddleRow() {
            GridOutcome outcome = buildGrid(
                    new Symbol[]{SEVEN, BAR,   CHERRY},
                    new Symbol[]{SEVEN, BAR,   CHERRY},
                    new Symbol[]{SEVEN, BAR,   CHERRY}
            );
            GameConfiguration config = buildConfig(
                    List.of(SEVEN, BAR, CHERRY),
                    List.of(SEVEN, BAR, CHERRY),
                    List.of(SEVEN, BAR, CHERRY)
            );
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);
            SpinResult result = engine.evaluate(outcome);

            assertThat(result.lineWins()).hasSizeGreaterThanOrEqualTo(3);
            assertThat(result.totalWin()).isGreaterThanOrEqualTo(35L);
            boolean hasBarWin = result.lineWins().stream()
                    .anyMatch(w -> w.winningSymbol().equals(BAR) && w.paylineId() == 2);
            assertThat(hasBarWin).isTrue();
        }
    }

    @Nested
    @DisplayName("Evaluation: Wild Substitution")
    class WildSubstitutionTests {

        @Test
        @DisplayName("Wild in first position substitutes so SEVEN×3 win occurs")
        void wildLeadingSubstitution() {
            GridOutcome outcome = buildGrid(
                    new Symbol[]{WILD,  BAR,  CHERRY},
                    new Symbol[]{SEVEN, BAR,  CHERRY},
                    new Symbol[]{SEVEN, BAR,  CHERRY}
            );
            GameConfiguration config = buildConfig(
                    List.of(WILD, BAR, CHERRY),
                    List.of(SEVEN, BAR, CHERRY),
                    List.of(SEVEN, BAR, CHERRY)
            );
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);
            SpinResult result = engine.evaluate(outcome);

            boolean hasWildWin = result.lineWins().stream()
                    .anyMatch(w -> w.paylineId() == 1 && w.winningSymbol().equals(SEVEN)
                            && w.matchCount() == 3 && w.winAmount() == 20L);
            assertThat(hasWildWin).isTrue();
        }

        @Test
        @DisplayName("Wild in middle position completes a 3-match run")
        void wildMiddleSubstitution() {
            // Row0: SEVEN, WILD, SEVEN → SEVEN×3 win
            GridOutcome outcome = buildGrid(
                    new Symbol[]{SEVEN, BAR,  CHERRY},
                    new Symbol[]{WILD,  BAR,  CHERRY},
                    new Symbol[]{SEVEN, BAR,  CHERRY}
            );
            GameConfiguration config = buildConfig(
                    List.of(SEVEN, BAR, CHERRY),
                    List.of(WILD, BAR, CHERRY),
                    List.of(SEVEN, BAR, CHERRY)
            );
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);
            SpinResult result = engine.evaluate(outcome);

            boolean topRowWin = result.lineWins().stream()
                    .anyMatch(w -> w.paylineId() == 1 && w.winningSymbol().equals(SEVEN)
                            && w.matchCount() == 3);
            assertThat(topRowWin).isTrue();
        }

        @Test
        @DisplayName("All three reels Wild on top row → Wild wins as own symbol")
        void allWildsTopRow() {
            GridOutcome outcome = buildGrid(
                    new Symbol[]{WILD, BAR,  CHERRY},
                    new Symbol[]{WILD, BAR,  CHERRY},
                    new Symbol[]{WILD, BAR,  CHERRY}
            );
            GameConfiguration config = buildConfig(
                    List.of(WILD, BAR, CHERRY),
                    List.of(WILD, BAR, CHERRY),
                    List.of(WILD, BAR, CHERRY)
            );
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);
            SpinResult result = engine.evaluate(outcome);

            // All-Wild top row → WILD×3 payout = 50
            boolean wildWin = result.lineWins().stream()
                    .anyMatch(w -> w.paylineId() == 1
                            && w.winningSymbol().equals(WILD)
                            && w.winAmount() == 50L);
            assertThat(wildWin).isTrue();
        }

        @Test
        @DisplayName("Wild should NOT substitute for Scatter")
        void wildDoesNotSubstituteForScatter() {
            GridOutcome outcome = buildGrid(
                    new Symbol[]{WILD,    BAR, CHERRY},
                    new Symbol[]{SCATTER, BAR, CHERRY},
                    new Symbol[]{SEVEN,   BAR, CHERRY}
            );
            GameConfiguration config = buildConfig(
                    List.of(WILD, BAR, CHERRY),
                    List.of(SCATTER, BAR, CHERRY),
                    List.of(SEVEN, BAR, CHERRY)
            );
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);
            SpinResult result = engine.evaluate(outcome);

            // Top row must NOT have a 3-match line win (Scatter breaks the chain)
            boolean hasTopRowThreeMatch = result.lineWins().stream()
                    .anyMatch(w -> w.paylineId() == 1 && w.matchCount() == 3);
            assertThat(hasTopRowThreeMatch).isFalse();
        }
    }

    @Nested
    @DisplayName("Evaluation: Scatter Wins")
    class ScatterTests {

        @Test
        @DisplayName("3 Scatters anywhere on grid should award scatter payout")
        void threeScattersAnywhere() {
            GridOutcome outcome = buildGrid(
                    new Symbol[]{SCATTER, BAR,     CHERRY},
                    new Symbol[]{SEVEN,   SCATTER, BAR},
                    new Symbol[]{BAR,     CHERRY,  SCATTER}
            );
            GameConfiguration config = buildConfig(
                    List.of(SCATTER, BAR, CHERRY),
                    List.of(SEVEN, SCATTER, BAR),
                    List.of(BAR, CHERRY, SCATTER)
            );
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);
            SpinResult result = engine.evaluate(outcome);

            assertThat(result.scatterCount()).isEqualTo(3);
            assertThat(result.scatterWin()).isEqualTo(200L);
            assertThat(result.isScatterTriggered()).isTrue();
        }

        @Test
        @DisplayName("1 Scatter should not award payout if no payout defined for count=1")
        void oneScatterNoPayout() {
            GridOutcome outcome = buildGrid(
                    new Symbol[]{SCATTER, BAR,  CHERRY},
                    new Symbol[]{SEVEN,   BAR,  CHERRY},
                    new Symbol[]{SEVEN,   BAR,  CHERRY}
            );
            GameConfiguration config = buildConfig(
                    List.of(SCATTER, BAR, CHERRY),
                    List.of(SEVEN, BAR, CHERRY),
                    List.of(SEVEN, BAR, CHERRY)
            );
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);
            SpinResult result = engine.evaluate(outcome);

            assertThat(result.scatterCount()).isEqualTo(1);
            assertThat(result.scatterWin()).isZero();
        }

        @Test
        @DisplayName("Scatter wins should be independent of payline evaluation")
        void scatterAndLineWinCombined() {
            GameConfiguration config = buildConfig(
                    List.of(SEVEN, BAR, SCATTER),
                    List.of(SEVEN, SCATTER, CHERRY),
                    List.of(SEVEN, BAR, CHERRY)
            );
            GridOutcome outcome = buildGrid(
                    new Symbol[]{SEVEN, BAR,     SCATTER},
                    new Symbol[]{SEVEN, SCATTER, CHERRY},
                    new Symbol[]{SEVEN, BAR,     CHERRY}
            );
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);
            SpinResult result = engine.evaluate(outcome);

            boolean hasTopRowWin = result.lineWins().stream()
                    .anyMatch(w -> w.paylineId() == 1 && w.winAmount() == 20L);
            assertThat(hasTopRowWin).isTrue();

            assertThat(result.scatterCount()).isEqualTo(2);
            assertThat(result.scatterWin()).isZero();
        }
    }

    @Nested
    @DisplayName("Evaluation: Multi-Line Win")
    class MultiLineWinTests {

        @Test
        @DisplayName("Uniform grid produces wins on top, middle, and bottom rows simultaneously")
        void threeRowWins() {
            GridOutcome outcome = buildGrid(
                    new Symbol[]{SEVEN, BAR,  CHERRY},
                    new Symbol[]{SEVEN, BAR,  CHERRY},
                    new Symbol[]{SEVEN, BAR,  CHERRY}
            );
            GameConfiguration config = buildConfig(
                    List.of(SEVEN, BAR, CHERRY),
                    List.of(SEVEN, BAR, CHERRY),
                    List.of(SEVEN, BAR, CHERRY)
            );
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);
            SpinResult result = engine.evaluate(outcome);

            assertThat(result.lineWins()).hasSizeGreaterThanOrEqualTo(3);
            assertThat(result.winningLineCount()).isGreaterThanOrEqualTo(3);
            assertThat(result.lineWins()).anySatisfy(w -> {
                assertThat(w.paylineId()).isEqualTo(1);
                assertThat(w.winAmount()).isEqualTo(20L);
            });
            assertThat(result.lineWins()).anySatisfy(w -> {
                assertThat(w.paylineId()).isEqualTo(2);
                assertThat(w.winAmount()).isEqualTo(10L);
            });
            assertThat(result.lineWins()).anySatisfy(w -> {
                assertThat(w.paylineId()).isEqualTo(3);
                assertThat(w.winAmount()).isEqualTo(5L);
            });
        }
    }

    @Nested
    @DisplayName("SpinResult Integrity Tests")
    class SpinResultIntegrityTests {

        @Test
        @DisplayName("totalWin should equal sum of all lineWins + scatterWin")
        void totalWinConsistency() {
            GridOutcome outcome = buildGrid(
                    new Symbol[]{SEVEN, SEVEN, SEVEN},
                    new Symbol[]{SEVEN, SEVEN, SEVEN},
                    new Symbol[]{SEVEN, SEVEN, SEVEN}
            );
            GameConfiguration config = buildConfig(
                    List.of(SEVEN, SEVEN, SEVEN),
                    List.of(SEVEN, SEVEN, SEVEN),
                    List.of(SEVEN, SEVEN, SEVEN)
            );
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);
            SpinResult result = engine.evaluate(outcome);

            long expectedTotal = result.lineWins().stream().mapToLong(PaylineWin::winAmount).sum()
                    + result.scatterWin();
            assertThat(result.totalWin()).isEqualTo(expectedTotal);
        }

        @Test
        @DisplayName("SpinResult lineWins list should be immutable")
        void spinResultImmutability() {
            GridOutcome outcome = buildGrid(
                    new Symbol[]{SEVEN, BAR, CHERRY},
                    new Symbol[]{BAR,   BAR, BAR},
                    new Symbol[]{CHERRY, BAR, CHERRY}
            );
            GameConfiguration config = buildConfig(
                    List.of(SEVEN, BAR, CHERRY),
                    List.of(BAR, BAR, BAR),
                    List.of(CHERRY, BAR, CHERRY)
            );
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);
            SpinResult result = engine.evaluate(outcome);

            assertThatThrownBy(() -> result.lineWins().add(null))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    @DisplayName("PaylineWin Record Validation Tests")
    class PaylineWinValidationTests {

        @Test
        @DisplayName("Should construct valid PaylineWin successfully")
        void validPaylineWin() {
            PaylineWin win = new PaylineWin(1, "Top Row", SEVEN, 3, 20L);
            assertThat(win.paylineId()).isEqualTo(1);
            assertThat(win.paylineName()).isEqualTo("Top Row");
            assertThat(win.winningSymbol()).isEqualTo(SEVEN);
            assertThat(win.matchCount()).isEqualTo(3);
            assertThat(win.winAmount()).isEqualTo(20L);
        }

        @Test
        @DisplayName("Should reject invalid PaylineWin parameters")
        void invalidPaylineWin() {
            assertThatThrownBy(() -> new PaylineWin(0, "X", SEVEN, 3, 20L))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new PaylineWin(1, "", SEVEN, 3, 20L))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new PaylineWin(1, "X", null, 3, 20L))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new PaylineWin(1, "X", SEVEN, 1, 20L))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new PaylineWin(1, "X", SEVEN, 3, -1L))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("Full Integration: ReelSpinner + SpinEvaluationEngine")
    class IntegrationTests {

        @Test
        @DisplayName("Deterministic spin should produce fully verifiable result end-to-end")
        void endToEndDeterministicSpin() {
            List<Symbol> strip = List.of(SEVEN, BAR, CHERRY);
            GameConfiguration config = buildConfig(strip, strip, strip);

            ReelSpinner spinner  = new ReelSpinner(config, new DeterministicRng(0, 0, 0));
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);

            GridOutcome outcome = spinner.spin();
            SpinResult result   = engine.evaluate(outcome);

            assertThat(result.lineWins()).hasSizeGreaterThanOrEqualTo(3);
            long lineTotal = result.lineWins().stream().mapToLong(PaylineWin::winAmount).sum();
            assertThat(lineTotal).isGreaterThanOrEqualTo(35L);
            assertThat(result.totalWin()).isEqualTo(lineTotal + result.scatterWin());
        }
    }
}
