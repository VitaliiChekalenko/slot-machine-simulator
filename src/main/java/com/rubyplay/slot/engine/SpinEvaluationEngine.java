package com.rubyplay.slot.engine;

import com.rubyplay.slot.model.GameConfiguration;
import com.rubyplay.slot.model.GridOutcome;
import com.rubyplay.slot.model.Payline;
import com.rubyplay.slot.model.Paytable;
import com.rubyplay.slot.model.SlotCoordinate;
import com.rubyplay.slot.model.Symbol;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Core evaluation engine that analyses a {@link GridOutcome} against a {@link GameConfiguration}
 * and produces a {@link SpinResult} with all winning paylines and scatter wins.
 *
 * <h2>Evaluation Rules</h2>
 * <ul>
 *   <li><b>Line wins:</b> Symbols are compared left-to-right along each payline's coordinates.
 *       A Wild symbol substitutes for any regular (non-Scatter) symbol.
 *       The run continues while the next symbol either matches the anchor symbol or is Wild.
 *       Payout is awarded for the longest consecutive run from reel 1 that is >= 2 (configurable).</li>
 *   <li><b>Scatter wins:</b> Scatter symbols pay independently of payline position.
 *       All Scatter symbols visible anywhere on the grid are counted, and the payout for that
 *       count is looked up directly from the Scatter symbol's payout table.</li>
 *   <li><b>Wild cannot substitute for Scatter.</b></li>
 * </ul>
 *
 * <h2>Performance</h2>
 * The evaluation is designed for the 10 M-spin simulation loop:
 * <ul>
 *   <li>No per-spin heap allocations on the non-winning path (no {@code ArrayList} created).</li>
 *   <li>Direct array access via {@code GridOutcome.getSymbol(col, row)} — O(1).</li>
 *   <li>{@link ArrayList} is only allocated when at least one payline win is found.</li>
 * </ul>
 */
public final class SpinEvaluationEngine {

    /** Minimum number of matching symbols left-to-right to qualify as a win. */
    private static final int MIN_MATCH = 2;

    private final GameConfiguration config;

    /**
     * Constructs an evaluation engine for the given game configuration.
     *
     * @param config Validated, immutable game configuration (paylines, paytable, matrix).
     */
    public SpinEvaluationEngine(GameConfiguration config) {
        this.config = Objects.requireNonNull(config, "GameConfiguration cannot be null");
    }

    /**
     * Evaluates a spin's grid outcome and returns the complete {@link SpinResult}.
     *
     * @param outcome The visible symbol grid produced by {@link ReelSpinner}.
     * @return A fully populated {@link SpinResult} (totalWin = 0 on a non-winning spin).
     */
    public SpinResult evaluate(GridOutcome outcome) {
        Objects.requireNonNull(outcome, "GridOutcome cannot be null");

        List<PaylineWin> lineWins = evaluatePaylines(outcome);
        long lineTotal = lineWins.stream().mapToLong(PaylineWin::winAmount).sum();

        ScatterResult scatter = evaluateScatter(outcome);

        long totalWin = lineTotal + scatter.win();

        return new SpinResult(totalWin, lineWins, scatter.win(), scatter.count(), outcome);
    }

    /**
     * Iterates every defined payline and checks for winning runs using Wild substitution.
     *
     * @param outcome The evaluated grid.
     * @return List of {@link PaylineWin} for each winning line (empty list if none).
     */
    private List<PaylineWin> evaluatePaylines(GridOutcome outcome) {
        List<PaylineWin> wins = null;          // lazy allocation — avoids GC on non-winning spins
        Paytable paytable = config.getPaytable();
        Optional<Symbol> wildOpt = paytable.findWildSymbol();

        for (Payline payline : config.getPaylines()) {
            PaylineWin win = evaluateSinglePayline(outcome, payline, wildOpt.orElse(null));
            if (win != null) {
                if (wins == null) wins = new ArrayList<>();
                wins.add(win);
            }
        }
        return (wins != null) ? wins : List.of();
    }

    /**
     * Evaluates a single payline from left to right.
     *
     * <p>Algorithm:
     * <ol>
     *   <li>Read the symbol at position 0 of the payline. If it is a Scatter, skip (Scatter doesn't count on paylines).
     *       If it is a Wild, the "anchor" is determined by the first non-Wild symbol encountered.</li>
     *   <li>Extend the run as long as symbols match the anchor (directly or via Wild substitution).</li>
     *   <li>If the run length >= {@value MIN_MATCH} and a payout exists, record a {@link PaylineWin}.</li>
     * </ol>
     * </p>
     *
     * @param outcome  The grid being evaluated.
     * @param payline  The payline definition (ordered coordinates, left to right).
     * @param wild     The Wild symbol for this game (may be {@code null} if no Wild defined).
     * @return A {@link PaylineWin} if this payline wins, or {@code null} otherwise.
     */
    private PaylineWin evaluateSinglePayline(GridOutcome outcome, Payline payline, Symbol wild) {
        int length = payline.length();
        Symbol anchor = null;
        int matchCount = 0;
        int wildPrefixCount = 0;

        for (int i = 0; i < length; i++) {
            SlotCoordinate coord = payline.getPosition(i);
            Symbol sym = outcome.getSymbol(coord);

            if (sym.isScatter()) {
                break;
            }

            if (anchor == null) {
                if (isWild(sym, wild)) {
                    wildPrefixCount++;
                    matchCount++;
                } else {
                    anchor = sym;
                    matchCount++;
                }
            } else {
                if (isWild(sym, wild) || sym.equals(anchor)) {
                    matchCount++;
                } else {
                    break;
                }
            }
        }

        if (anchor == null && wildPrefixCount > 0) {
            anchor = wild;
        }

        if (anchor == null || matchCount < MIN_MATCH) {
            return null;
        }

        long payout = config.getPaytable().getPayout(anchor, matchCount);
        if (payout <= 0) {
            return null;
        }

        return new PaylineWin(payline.getId(), payline.getName(), anchor, matchCount, payout);
    }

    /**
     * Returns {@code true} if the symbol is a Wild substitute.
     *
     * @param sym  Symbol to check.
     * @param wild The Wild symbol for this game (may be {@code null}).
     */
    private boolean isWild(Symbol sym, Symbol wild) {
        return wild != null && sym.equals(wild);
    }

    /**
     * Counts all Scatter symbols visible anywhere on the grid and computes the scatter payout.
     *
     * @param outcome The grid being evaluated.
     * @return A {@link ScatterResult} with count and win amount.
     */
    private ScatterResult evaluateScatter(GridOutcome outcome) {
        Optional<Symbol> scatterOpt = config.getPaytable().findScatterSymbol();
        if (scatterOpt.isEmpty()) {
            return ScatterResult.NONE;
        }

        Symbol scatterSymbol = scatterOpt.get();
        int count = 0;

        for (int col = 0; col < outcome.getColumns(); col++) {
            for (int row = 0; row < outcome.getRows(); row++) {
                if (outcome.getSymbol(col, row).equals(scatterSymbol)) {
                    count++;
                }
            }
        }

        long win = (count > 0) ? scatterSymbol.getPayout(count) : 0L;
        return new ScatterResult(count, win);
    }

    /**
     * Internal value carrier for scatter evaluation results.
     * Using a private record keeps {@link SpinResult}'s API clean and avoids
     * exposing an intermediate type as a public API concern.
     *
     * @param count Number of scatter symbols found on the visible grid.
     * @param win   Credits awarded by the scatter payout table.
     */
    private record ScatterResult(int count, long win) {
        static final ScatterResult NONE = new ScatterResult(0, 0L);
    }
}
