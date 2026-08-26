package com.rubyplay.slot.engine;

import com.rubyplay.slot.model.GameConfiguration;
import com.rubyplay.slot.model.GridOutcome;
import com.rubyplay.slot.model.Payline;
import com.rubyplay.slot.model.SlotCoordinate;
import com.rubyplay.slot.model.Symbol;
import com.rubyplay.slot.model.SymbolGrid;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Core evaluation engine that scores a visible symbol window against the game's
 * paylines, paytable and scatter rules.
 *
 * <h2>Evaluation Rules</h2>
 * <ul>
 *   <li><b>Line wins:</b> symbols are compared left-to-right along each payline.
 *       A Wild substitutes for any regular (non-Scatter) symbol. The winning run must be
 *       at least {@code minMatch} long (default {@value #DEFAULT_MIN_MATCH}, per the PAR
 *       sheet rule "pays only 3 of a kind"), and the actual award is always gated by the
 *       paytable — a run length with no defined payout wins nothing.</li>
 *   <li><b>All-Wild line</b> pays as the Wild symbol itself.</li>
 *   <li><b>Scatter wins:</b> Scatters pay on total count anywhere on the grid,
 *       independent of paylines. Wild does not substitute for Scatter.</li>
 * </ul>
 *
 * <h2>Two evaluation tiers</h2>
 * <ul>
 *   <li>{@link #evaluate(GridOutcome)} — rich result with per-line details; for API,
 *       tests and single-spin flows.</li>
 *   <li>{@link #evaluateTotalWin(SymbolGrid)} — bulk path returning just the win amount,
 *       used by the 10M-round simulation loop. Allocates only on winning lines
 *       (one small {@link PaylineWin} record), nothing on losing spins.</li>
 * </ul>
 *
 * <p>Wild and Scatter symbols are resolved once at construction time — the previous
 * implementation re-created {@code Optional} wrappers on every spin.</p>
 */
public final class SpinEvaluationEngine {

    /**
     * Default minimum run length for a line win, per the PAR sheet rule
     * "paying on 5 paylines only 3 of a kind of the same symbol".
     */
    public static final int DEFAULT_MIN_MATCH = 3;

    private final GameConfiguration config;
    private final Payline[] paylines;   // flat cache — no iterator allocation in the hot loop
    private final Symbol wild;          // may be null (game without Wild)
    private final Symbol scatter;       // may be null (game without Scatter)
    private final int minMatch;

    /**
     * Constructs an evaluation engine with the standard "3 of a kind" minimum run.
     *
     * @param config Validated, immutable game configuration (paylines, paytable, matrix).
     */
    public SpinEvaluationEngine(GameConfiguration config) {
        this(config, DEFAULT_MIN_MATCH);
    }

    /**
     * Constructs an evaluation engine with an explicit minimum winning run length.
     *
     * <p>The paytable remains the final authority: a run of {@code minMatch} symbols
     * still pays zero unless the paytable defines a payout for that count.</p>
     *
     * @param config   Validated, immutable game configuration.
     * @param minMatch Minimum consecutive matches from reel 0 to qualify as a win (>= 1).
     */
    public SpinEvaluationEngine(GameConfiguration config, int minMatch) {
        this.config = Objects.requireNonNull(config, "GameConfiguration cannot be null");
        if (minMatch < 1) {
            throw new IllegalArgumentException("minMatch must be >= 1: " + minMatch);
        }
        this.minMatch = minMatch;
        this.paylines = config.getPaylines().toArray(new Payline[0]);
        this.wild     = config.getPaytable().findWildSymbol().orElse(null);
        this.scatter  = config.getPaytable().findScatterSymbol().orElse(null);
    }

    /**
     * Evaluates a spin's grid outcome and returns the complete rich {@link SpinResult}.
     *
     * @param outcome The visible symbol grid produced by {@link ReelSpinner}.
     * @return A fully populated {@link SpinResult} (totalWin = 0 on a non-winning spin).
     */
    public SpinResult evaluate(GridOutcome outcome) {
        Objects.requireNonNull(outcome, "GridOutcome cannot be null");

        List<PaylineWin> wins = null;   // lazy allocation — losing spins allocate no list
        long lineTotal = 0L;
        for (Payline payline : paylines) {
            PaylineWin win = scanPayline(outcome, payline);
            if (win != null) {
                if (wins == null) {
                    wins = new ArrayList<>(paylines.length);
                }
                wins.add(win);
                lineTotal += win.winAmount();
            }
        }

        int scatterCount = countScatters(outcome);
        long scatterWin  = scatterPayout(scatterCount);

        return new SpinResult(lineTotal + scatterWin,
                (wins != null) ? wins : List.of(),
                scatterWin, scatterCount, outcome);
    }

    /**
     * Bulk evaluation path for the simulation loop: computes only the total win amount.
     *
     * <p>No {@link SpinResult}, no list, no stream — the only allocation is one
     * {@link PaylineWin} record per <i>winning</i> line (roughly one spin in six for the
     * Rubyplay model), which is negligible against the previous ~7.5 KB-per-spin churn.</p>
     *
     * @param grid Any symbol window view (typically a reusable {@link com.rubyplay.slot.model.ArraySymbolGrid}).
     * @return Total win in credits for this window (0 for a losing spin).
     */
    public long evaluateTotalWin(SymbolGrid grid) {
        long total = 0L;
        for (Payline payline : paylines) {
            PaylineWin win = scanPayline(grid, payline);
            if (win != null) {
                total += win.winAmount();
            }
        }
        return total + scatterPayout(countScatters(grid));
    }

    /**
     * Scans a single payline left to right and returns its win, or {@code null}.
     *
     * <p>Algorithm:</p>
     * <ol>
     *   <li>A Scatter on the line breaks the run immediately (Scatter never line-pays
     *       and Wild never substitutes for it).</li>
     *   <li>Leading Wilds extend the run; the "anchor" symbol is the first non-Wild.</li>
     *   <li>The run continues while cells match the anchor directly or via Wild.</li>
     *   <li>An all-Wild run anchors to the Wild symbol itself.</li>
     *   <li>The run wins if its length is {@code >= minMatch} <b>and</b> the paytable
     *       defines a positive payout for (anchor, length).</li>
     * </ol>
     *
     * @param grid    The window being evaluated.
     * @param payline The payline definition (ordered coordinates, left to right).
     * @return A {@link PaylineWin} if this payline wins, or {@code null} otherwise.
     */
    private PaylineWin scanPayline(SymbolGrid grid, Payline payline) {
        int length = payline.length();
        Symbol anchor = null;
        int matchCount = 0;

        for (int i = 0; i < length; i++) {
            SlotCoordinate coord = payline.getPosition(i);
            Symbol sym = grid.symbolAt(coord.column(), coord.row());

            if (sym.isScatter()) {
                break;
            }
            if (isWild(sym)) {
                matchCount++;
                continue;                       // wild extends any run, anchor unchanged
            }
            if (anchor == null) {
                anchor = sym;                   // first concrete symbol anchors the run
                matchCount++;
            } else if (sym.equals(anchor)) {
                matchCount++;
            } else {
                break;                          // run broken by a different symbol
            }
        }

        if (anchor == null) {
            anchor = wild;                      // all-Wild (or empty) run pays as Wild
        }
        if (anchor == null || matchCount < minMatch) {
            return null;
        }

        long payout = anchor.getPayout(matchCount);
        if (payout <= 0) {
            return null;
        }
        return new PaylineWin(payline.getId(), payline.getName(), anchor, matchCount, payout);
    }

    /**
     * Counts Scatter symbols anywhere on the visible window.
     */
    private int countScatters(SymbolGrid grid) {
        if (scatter == null) {
            return 0;
        }
        int columns = config.getColumns();
        int rows    = config.getRows();
        int count   = 0;
        for (int col = 0; col < columns; col++) {
            for (int row = 0; row < rows; row++) {
                if (grid.symbolAt(col, row).equals(scatter)) {
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * Looks up the scatter payout for the given count (0 if none defined).
     */
    private long scatterPayout(int scatterCount) {
        if (scatter == null || scatterCount == 0) {
            return 0L;
        }
        return scatter.getPayout(scatterCount);
    }

    /**
     * Returns {@code true} if the symbol is this game's Wild.
     */
    private boolean isWild(Symbol sym) {
        return wild != null && sym.equals(wild);
    }
}
