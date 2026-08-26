package com.rubyplay.slot.engine;

import com.rubyplay.slot.model.ArraySymbolGrid;
import com.rubyplay.slot.model.GameConfiguration;
import com.rubyplay.slot.model.GridMatrix;
import com.rubyplay.slot.model.GridOutcome;
import com.rubyplay.slot.model.Payline;
import com.rubyplay.slot.model.Reel;
import com.rubyplay.slot.model.SlotCoordinate;
import com.rubyplay.slot.model.Symbol;
import com.rubyplay.slot.rng.DeterministicRng;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Advanced edge-case tests for the evaluation engine, closing the gaps of the
 * original suite:
 *
 * <ul>
 *   <li><b>Parameterized wild-substitution matrix</b> — every wild/anchor/scatter
 *       permutation on a single isolated payline with its exact expected payout,
 *       mirroring how the PAR sheet counts Hits (all-wild counted as W1, mixed
 *       wild runs counted as the anchor symbol).</li>
 *   <li><b>Cyclic wrap-around</b> — a stop on the last strip index must show
 *       symbols {@code [last, 0, 1]}.</li>
 *   <li><b>minMatch configurability</b> — the "3 of a kind" rule is data/config
 *       driven, not hardcoded.</li>
 *   <li><b>Rich vs bulk path equivalence</b> — {@code evaluate().totalWin()} and
 *       {@code evaluateTotalWin()} must agree on thousands of randomized grids,
 *       guarding against the two paths drifting apart.</li>
 * </ul>
 */
@DisplayName("Spin Evaluation Edge Cases")
class SpinEvaluationEdgeCaseTest {

    private static final Symbol WILD    = Symbol.wild("W1", "Wild", 2000L);
    private static final Symbol H1      = Symbol.of("H1", "Seven", 800L);
    private static final Symbol L4      = Symbol.of("L4", "Cherry", 10L);
    private static final Symbol SCATTER = Symbol.scatter("SCA", "Scatter", 200L);

    /**
     * Config with a SINGLE top-row payline so each case tests exactly one line.
     */
    private static GameConfiguration singleLineConfig() {
        List<Symbol> strip = List.of(WILD, H1, L4, SCATTER);
        return GameConfiguration.builder()
                .matrix(3, 3)
                .betCost(10)
                .symbols(List.of(WILD, H1, L4, SCATTER))
                .addPayline(Payline.of(1, "Top Row",
                        SlotCoordinate.of(0, 0), SlotCoordinate.of(1, 0), SlotCoordinate.of(2, 0)))
                .addReelStrip(Reel.of(0, strip))
                .addReelStrip(Reel.of(1, strip))
                .addReelStrip(Reel.of(2, strip))
                .build();
    }

    /**
     * Builds a 3x3 grid where the TOP ROW is the given triple and the two lower rows
     * are neutral non-winning filler (L4, H1 alternating so no other line could win
     * even if paylines existed).
     */
    private static GridOutcome topRow(Symbol a, Symbol b, Symbol c) {
        Symbol[][] grid = {
                {a, L4, H1},
                {b, H1, L4},
                {c, L4, H1}
        };
        return new GridOutcome(GridMatrix.standard3x3(), grid, new int[]{0, 0, 0});
    }

    @Nested
    @DisplayName("Parameterized wild/scatter payline matrix (PAR sheet semantics)")
    class WildMatrixTests {

        static Stream<Arguments> paylineCases() {
            return Stream.of(
                    // pure runs
                    Arguments.of(WILD, WILD, WILD, 2000L, "all-wild pays as W1 itself"),
                    Arguments.of(H1,   H1,   H1,    800L, "pure 3-of-a-kind"),
                    Arguments.of(L4,   L4,   L4,     10L, "pure low symbol"),
                    // wild prefix — anchor discovered later (counted as anchor's hit in PAR sheet)
                    Arguments.of(WILD, WILD, H1,    800L, "W W H1 pays as H1, not as wilds"),
                    Arguments.of(WILD, H1,   WILD,  800L, "W H1 W pays as H1"),
                    Arguments.of(H1,   WILD, WILD,  800L, "H1 W W pays as H1"),
                    Arguments.of(WILD, WILD, L4,     10L, "W W L4 pays as L4"),
                    Arguments.of(WILD, H1,   H1,    800L, "leading wild joins run"),
                    Arguments.of(H1,   WILD, H1,    800L, "middle wild joins run"),
                    // broken runs — must pay nothing (only 3 of a kind pays)
                    Arguments.of(H1,   H1,   L4,      0L, "2 of a kind pays nothing"),
                    Arguments.of(H1,   L4,   H1,      0L, "gap breaks the run"),
                    Arguments.of(L4,   H1,   H1,      0L, "run must start at reel 0"),
                    // scatter interaction on the line
                    Arguments.of(SCATTER, H1, H1,     0L, "scatter at position 0 kills the line"),
                    Arguments.of(H1, SCATTER, H1,     0L, "scatter breaks the run (wild can't fix)"),
                    Arguments.of(WILD, WILD, SCATTER, 0L, "two wilds + scatter: no 3-run, no wild pair pay")
            );
        }

        @ParameterizedTest(name = "[{index}] {4}")
        @MethodSource("paylineCases")
        void paylineEvaluation(Symbol a, Symbol b, Symbol c, long expectedLineWin, String description) {
            SpinEvaluationEngine engine = new SpinEvaluationEngine(singleLineConfig());
            SpinResult result = engine.evaluate(topRow(a, b, c));

            long lineWin = result.lineWins().stream().mapToLong(PaylineWin::winAmount).sum();
            assertThat(lineWin).as(description).isEqualTo(expectedLineWin);
        }

        @Test
        @DisplayName("Scatter on the line still counts toward the scatter total")
        void scatterOnLineCountsAsScatter() {
            SpinEvaluationEngine engine = new SpinEvaluationEngine(singleLineConfig());
            // top row holds 2 scatters, third scatter in a lower row => 3 anywhere => 200
            Symbol[][] grid = {
                    {SCATTER, L4, H1},
                    {SCATTER, H1, L4},
                    {H1,      SCATTER, H1}
            };
            SpinResult result = engine.evaluate(
                    new GridOutcome(GridMatrix.standard3x3(), grid, new int[]{0, 0, 0}));

            assertThat(result.scatterCount()).isEqualTo(3);
            assertThat(result.scatterWin()).isEqualTo(200L);
            assertThat(result.lineWins()).isEmpty();
            assertThat(result.totalWin()).isEqualTo(200L);
        }
    }

    @Nested
    @DisplayName("Reel wrap-around (cyclic strips)")
    class WrapAroundTests {

        @Test
        @DisplayName("Stop on the last strip index shows [last, 0, 1]")
        void stopOnLastIndexWraps() {
            List<Symbol> strip = List.of(H1, L4, WILD, SCATTER);   // size 4, last index 3
            GameConfiguration config = GameConfiguration.builder()
                    .matrix(3, 3)
                    .betCost(10)
                    .symbols(List.of(WILD, H1, L4, SCATTER))
                    .addPayline(Payline.of(1, "Top Row",
                            SlotCoordinate.of(0, 0), SlotCoordinate.of(1, 0), SlotCoordinate.of(2, 0)))
                    .addReelStrip(Reel.of(0, strip))
                    .addReelStrip(Reel.of(1, strip))
                    .addReelStrip(Reel.of(2, strip))
                    .build();

            // DeterministicRng(3): every reel stops at index 3 (bound 4 keeps value 3)
            ReelSpinner spinner = new ReelSpinner(config, new DeterministicRng(3));
            GridOutcome outcome = spinner.spin();

            for (int col = 0; col < 3; col++) {
                assertThat(outcome.getSymbol(col, 0)).isEqualTo(SCATTER); // index 3
                assertThat(outcome.getSymbol(col, 1)).isEqualTo(H1);      // wraps to 0
                assertThat(outcome.getSymbol(col, 2)).isEqualTo(L4);      // wraps to 1
            }
            assertThat(outcome.getStopPositions()).containsExactly(3, 3, 3);
        }

        @Test
        @DisplayName("spinInto fills reusable buffers identically to spin()")
        void spinIntoMatchesSpin() {
            List<Symbol> strip = List.of(H1, L4, WILD, SCATTER);
            GameConfiguration config = GameConfiguration.builder()
                    .matrix(3, 3)
                    .betCost(10)
                    .symbols(List.of(WILD, H1, L4, SCATTER))
                    .addPayline(Payline.of(1, "Top",
                            SlotCoordinate.of(0, 0), SlotCoordinate.of(1, 0), SlotCoordinate.of(2, 0)))
                    .addReelStrip(Reel.of(0, strip))
                    .addReelStrip(Reel.of(1, strip))
                    .addReelStrip(Reel.of(2, strip))
                    .build();

            ReelSpinner spinnerA = new ReelSpinner(config, new DeterministicRng(1, 2, 3));
            ReelSpinner spinnerB = new ReelSpinner(config, new DeterministicRng(1, 2, 3));

            GridOutcome viaSpin = spinnerA.spin();

            Symbol[][] window = new Symbol[3][3];
            int[] stops = new int[3];
            spinnerB.spinInto(window, stops);

            assertThat(stops).containsExactly(viaSpin.getStopPositions());
            for (int c = 0; c < 3; c++) {
                for (int r = 0; r < 3; r++) {
                    assertThat(window[c][r]).isEqualTo(viaSpin.getSymbol(c, r));
                }
            }
        }
    }

    @Nested
    @DisplayName("minMatch is configuration, not a hardcoded rule")
    class MinMatchTests {

        private final Symbol pairPayer = new Symbol(
                "P", "PairPayer", Map.of(2, 5L, 3, 20L), false, false);

        private GameConfiguration pairConfig() {
            List<Symbol> strip = List.of(pairPayer, H1, L4);
            return GameConfiguration.builder()
                    .matrix(3, 3)
                    .betCost(10)
                    .symbols(List.of(pairPayer, H1, L4))
                    .addPayline(Payline.of(1, "Top Row",
                            SlotCoordinate.of(0, 0), SlotCoordinate.of(1, 0), SlotCoordinate.of(2, 0)))
                    .addReelStrip(Reel.of(0, strip))
                    .addReelStrip(Reel.of(1, strip))
                    .addReelStrip(Reel.of(2, strip))
                    .build();
        }

        private GridOutcome pairTopRow() {
            Symbol[][] grid = {
                    {pairPayer, H1, L4},
                    {pairPayer, L4, H1},
                    {H1,        H1, L4}
            };
            return new GridOutcome(GridMatrix.standard3x3(), grid, new int[]{0, 0, 0});
        }

        @Test
        @DisplayName("Default engine (minMatch=3) ignores a paying 2-run — PAR sheet rule")
        void defaultEngineIgnoresPairs() {
            SpinEvaluationEngine engine = new SpinEvaluationEngine(pairConfig());
            assertThat(engine.evaluate(pairTopRow()).totalWin()).isZero();
        }

        @Test
        @DisplayName("Engine with minMatch=2 honours the 2-run payout from the paytable")
        void relaxedEnginePaysPairs() {
            SpinEvaluationEngine engine = new SpinEvaluationEngine(pairConfig(), 2);
            assertThat(engine.evaluate(pairTopRow()).totalWin()).isEqualTo(5L);
        }

        @Test
        @DisplayName("Full 3-run pays identically under both settings")
        void threeRunUnaffected() {
            Symbol[][] grid = {
                    {pairPayer, H1, L4},
                    {pairPayer, L4, H1},
                    {pairPayer, H1, L4}
            };
            GridOutcome outcome = new GridOutcome(GridMatrix.standard3x3(), grid, new int[]{0, 0, 0});
            assertThat(new SpinEvaluationEngine(pairConfig()).evaluate(outcome).totalWin()).isEqualTo(20L);
            assertThat(new SpinEvaluationEngine(pairConfig(), 2).evaluate(outcome).totalWin()).isEqualTo(20L);
        }
    }

    @Nested
    @DisplayName("Rich path and bulk path must never disagree")
    class PathEquivalenceTests {

        @Test
        @DisplayName("evaluate().totalWin() == evaluateTotalWin() on 5,000 randomized grids")
        void richAndBulkAgreeOnRandomGrids() {
            GameConfiguration config = singleLineConfig();
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);
            Symbol[] pool = {WILD, H1, L4, SCATTER};
            Random random = new Random(42);   // seeded: reproducible, not flaky

            Symbol[][] window = new Symbol[3][3];
            ArraySymbolGrid view = new ArraySymbolGrid(window);

            for (int iteration = 0; iteration < 5_000; iteration++) {
                for (int c = 0; c < 3; c++) {
                    for (int r = 0; r < 3; r++) {
                        window[c][r] = pool[random.nextInt(pool.length)];
                    }
                }
                GridOutcome outcome = new GridOutcome(
                        GridMatrix.standard3x3(), window, new int[]{0, 0, 0});

                long rich = engine.evaluate(outcome).totalWin();
                long bulkFromView    = engine.evaluateTotalWin(view);
                long bulkFromOutcome = engine.evaluateTotalWin(outcome);

                assertThat(bulkFromView).as("bulk(view) vs rich at #%d", iteration).isEqualTo(rich);
                assertThat(bulkFromOutcome).as("bulk(outcome) vs rich at #%d", iteration).isEqualTo(rich);
            }
        }
    }
}
