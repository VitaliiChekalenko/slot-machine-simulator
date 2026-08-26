package com.rubyplay.slot.report;

import com.rubyplay.slot.simulation.SimulationResult;

import java.util.Locale;
import java.util.Objects;

/**
 * Formats a {@link SimulationResult} into a human-readable, fixed-width text report
 * suitable for console output and for pinning into project documentation.
 *
 * <p>All numbers are rendered with {@link Locale#US} so the report is stable regardless
 * of the machine's default locale (no {@code 93,36} vs {@code 93.36} surprises).</p>
 */
public final class SimulationReportFormatter {

    private static final String LINE  = "+--------------------------------------------------------------+";
    private static final String TITLE = "|                SLOT MACHINE SIMULATION REPORT                |";

    /**
     * Renders the full statistical report.
     *
     * @param result Aggregated simulation statistics.
     * @return Multi-line report string (no trailing newline).
     */
    public String format(SimulationResult result) {
        Objects.requireNonNull(result, "SimulationResult cannot be null");

        double ciHalf = result.rtpConfidenceHalfWidthPercent();
        StringBuilder sb = new StringBuilder(1024);

        sb.append(LINE).append('\n');
        sb.append(TITLE).append('\n');
        sb.append(LINE).append('\n');
        row(sb, "Math model",          result.modelSource());
        row(sb, "Rounds simulated",    String.format(Locale.US, "%,d", result.rounds()));
        row(sb, "Worker threads",      String.valueOf(result.threadCount()));
        row(sb, "Bet per round",       String.format(Locale.US, "%,d credits", result.betCost()));
        sb.append(LINE).append('\n');
        row(sb, "Total wagered",       String.format(Locale.US, "%,d credits", result.totalWagered()));
        row(sb, "Total returned",      String.format(Locale.US, "%,d credits", result.totalWon()));
        row(sb, "RTP",                 String.format(Locale.US, "%.4f %%", result.rtpPercent()));
        row(sb, "RTP 95% CI",          String.format(Locale.US, "[%.4f %%; %.4f %%]",
                result.rtpPercent() - ciHalf, result.rtpPercent() + ciHalf));
        row(sb, "Mean win / round",    String.format(Locale.US, "%.4f credits", result.meanWin()));
        row(sb, "Std deviation (win)", String.format(Locale.US, "%.4f credits", result.stdDev()));
        row(sb, "Volatility (per bet)", String.format(Locale.US, "%.4f", result.stdDev() / result.betCost()));
        sb.append(LINE).append('\n');
        row(sb, "Execution time",      String.format(Locale.US, "%,d ms", result.durationMillis()));
        row(sb, "Throughput",          String.format(Locale.US, "%,.0f spins/s", result.spinsPerSecond()));
        sb.append(LINE);

        return sb.toString();
    }

    /**
     * Appends one aligned {@code | label : value |} report row.
     * The label is passed as a format argument, never as a format string.
     */
    private void row(StringBuilder sb, String label, String value) {
        sb.append(String.format(Locale.US, "| %-20s : %-37s |%n", label, value));
    }
}
