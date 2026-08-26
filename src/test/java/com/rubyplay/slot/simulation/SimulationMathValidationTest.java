package com.rubyplay.slot.simulation;

import com.rubyplay.slot.engine.SpinEvaluationEngine;
import com.rubyplay.slot.model.ArraySymbolGrid;
import com.rubyplay.slot.model.GameConfiguration;
import com.rubyplay.slot.model.Payline;
import com.rubyplay.slot.model.Reel;
import com.rubyplay.slot.model.SlotCoordinate;
import com.rubyplay.slot.model.Symbol;
import com.rubyplay.slot.parser.MathModelParser;
import com.rubyplay.slot.rng.ThreadLocalRandomAdapter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Mathematical validation of the whole pipeline against the PAR sheet.
 *
 * <p>The crown jewel is {@link ExhaustiveEnumerationTests}: instead of hoping a Monte-Carlo
 * run lands close to theory, we enumerate <b>all</b> 61 × 58 × 54 = 191,052 stop combinations
 * and require the engine's exact RTP to equal the PAR sheet value 0.9335809099. This converts
 * "statistically plausible" into "provably correct" and also pins the rich and bulk evaluation
 * paths to each other across the entire outcome space.</p>
 */
@DisplayName("Simulation Math Validation (PAR sheet)")
class SimulationMathValidationTest {

    /** Theoretical RTP from the PAR sheet (cell X23 of 'Task math model'). */
    private static final double PAR_SHEET_RTP = 0.9335809099;

    private static GameConfiguration loadRubyplayModel() {
        return new MathModelParser().parseFromResource("rubyplay_math_model.json");
    }

    @Nested
    @DisplayName("Exhaustive enumeration — exact, not statistical")
    class ExhaustiveEnumerationTests {

        @Test
        @DisplayName("Engine RTP over all 191,052 stop combinations equals the PAR sheet exactly")
        void exhaustiveRtpMatchesParSheet() {
            GameConfiguration config = loadRubyplayModel();
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);

            Reel r0 = config.getReelStrip(0);
            Reel r1 = config.getReelStrip(1);
            Reel r2 = config.getReelStrip(2);
            int rows = config.getRows();

            Symbol[][] window = new Symbol[3][rows];
            ArraySymbolGrid view = new ArraySymbolGrid(window);

            long totalWin = 0;
            long combos = 0;
            for (int s0 = 0; s0 < r0.size(); s0++) {
                for (int s1 = 0; s1 < r1.size(); s1++) {
                    for (int s2 = 0; s2 < r2.size(); s2++) {
                        for (int row = 0; row < rows; row++) {
                            window[0][row] = r0.getSymbolAt(s0 + row);
                            window[1][row] = r1.getSymbolAt(s1 + row);
                            window[2][row] = r2.getSymbolAt(s2 + row);
                        }
                        totalWin += engine.evaluateTotalWin(view);
                        combos++;
                    }
                }
            }

            assertThat(combos).isEqualTo(61L * 58L * 54L);
            double exactRtp = (double) totalWin / (combos * config.getBetCost());
            assertThat(exactRtp).isCloseTo(PAR_SHEET_RTP, org.assertj.core.data.Offset.offset(5e-11));
        }

        @Test
        @DisplayName("Rich evaluate() agrees with bulk evaluateTotalWin() over the full outcome space")
        void richPathAgreesOverFullSpace() {
            GameConfiguration config = loadRubyplayModel();
            SpinEvaluationEngine engine = new SpinEvaluationEngine(config);

            Reel r0 = config.getReelStrip(0);
            Reel r1 = config.getReelStrip(1);
            Reel r2 = config.getReelStrip(2);
            int rows = config.getRows();

            Symbol[][] window = new Symbol[3][rows];
            ArraySymbolGrid view = new ArraySymbolGrid(window);
            int[] stops = new int[3];

            for (int s0 = 0; s0 < r0.size(); s0++) {
                for (int s1 = 0; s1 < r1.size(); s1++) {
                    for (int s2 = 0; s2 < r2.size(); s2++) {
                        stops[0] = s0; stops[1] = s1; stops[2] = s2;
                        for (int row = 0; row < rows; row++) {
                            window[0][row] = r0.getSymbolAt(s0 + row);
                            window[1][row] = r1.getSymbolAt(s1 + row);
                            window[2][row] = r2.getSymbolAt(s2 + row);
                        }
                        long bulk = engine.evaluateTotalWin(view);
                        long rich = engine.evaluate(new com.rubyplay.slot.model.GridOutcome(
                                config.getMatrix(), window, stops)).totalWin();
                        if (bulk != rich) {   // assert inside the loop only on failure — keeps it fast
                            assertThat(bulk)
                                    .as("paths disagree at stops (%d,%d,%d)", s0, s1, s2)
                                    .isEqualTo(rich);
                        }
                    }
                }
            }
        }
    }

    @Nested
    @DisplayName("Concurrent runner correctness")
    class RunnerTests {

        /**
         * A degenerate always-winning game: every reel shows only symbol A (pays 100),
         * 5 paylines => every spin wins exactly 500. Statistics become fully deterministic,
         * which lets us assert the concurrent pipeline EXACTLY: totals, mean and zero variance.
         */
        private GameConfiguration constantWinConfig() {
            Symbol a = Symbol.of("A", "Ace", 100L);
            List<Symbol> strip = List.of(a, a, a);
            return GameConfiguration.builder()
                    .matrix(3, 3)
                    .betCost(10)
                    .symbols(List.of(a))
                    .paylines(List.of(
                            Payline.of(1, "Top",    SlotCoordinate.of(0, 0), SlotCoordinate.of(1, 0), SlotCoordinate.of(2, 0)),
                            Payline.of(2, "Mid",    SlotCoordinate.of(0, 1), SlotCoordinate.of(1, 1), SlotCoordinate.of(2, 1)),
                            Payline.of(3, "Bottom", SlotCoordinate.of(0, 2), SlotCoordinate.of(1, 2), SlotCoordinate.of(2, 2)),
                            Payline.of(4, "DiagD",  SlotCoordinate.of(0, 0), SlotCoordinate.of(1, 1), SlotCoordinate.of(2, 2)),
                            Payline.of(5, "DiagU",  SlotCoordinate.of(0, 2), SlotCoordinate.of(1, 1), SlotCoordinate.of(2, 0))))
                    .addReelStrip(Reel.of(0, strip))
                    .addReelStrip(Reel.of(1, strip))
                    .addReelStrip(Reel.of(2, strip))
                    .build();
        }

        @ParameterizedTest(name = "rounds=997, threads={0}: exact totals regardless of split")
        @ValueSource(ints = {1, 2, 3, 7, 16})
        void exactTotalsForAnyThreadSplit(int threads) {
            // 997 is prime => uneven remainder distribution across every thread count
            SimulationRunner runner = new SimulationRunner(
                    constantWinConfig(), ThreadLocalRandomAdapter.getInstance());
            SimulationResult result = runner.run(
                    new SimulationConfig(997, threads, "constant-win"));

            assertThat(result.rounds()).isEqualTo(997);
            assertThat(result.totalWagered()).isEqualTo(9_970L);
            assertThat(result.totalWon()).isEqualTo(997L * 500L);
            assertThat(result.rtpPercent()).isEqualTo(5000.0);
            assertThat(result.meanWin()).isCloseTo(500.0, org.assertj.core.data.Offset.offset(1e-9));
            assertThat(result.stdDev()).isCloseTo(0.0, org.assertj.core.data.Offset.offset(1e-9));
        }

        @Test
        @DisplayName("2M-round Monte-Carlo lands within 5 sigma of the PAR sheet RTP")
        void monteCarloConvergesToTheory() {
            GameConfiguration config = loadRubyplayModel();
            SimulationRunner runner = new SimulationRunner(
                    config, ThreadLocalRandomAdapter.getInstance());
            long rounds = 2_000_000;
            SimulationResult result = runner.run(SimulationConfig.of(rounds, "rubyplay_math_model.json"));

            double sigmaPercent = result.stdDev()
                    / (Math.sqrt((double) rounds) * config.getBetCost()) * 100.0;
            assertThat(result.rtpPercent())
                    .as("RTP %.4f%% should be within 5 sigma (%.4f) of theory %.4f%%",
                            result.rtpPercent(), 5 * sigmaPercent, PAR_SHEET_RTP * 100)
                    .isCloseTo(PAR_SHEET_RTP * 100.0,
                            org.assertj.core.data.Offset.offset(5 * sigmaPercent));
        }
    }
}
