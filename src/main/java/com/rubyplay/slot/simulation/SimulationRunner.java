package com.rubyplay.slot.simulation;

import com.rubyplay.slot.engine.ReelSpinner;
import com.rubyplay.slot.engine.SpinEvaluationEngine;
import com.rubyplay.slot.model.ArraySymbolGrid;
import com.rubyplay.slot.model.GameConfiguration;
import com.rubyplay.slot.model.Symbol;
import com.rubyplay.slot.rng.RandomNumberGenerator;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * High-performance concurrent simulation runner executing millions of independent
 * game rounds and aggregating streaming statistics without storing per-round results.
 *
 * <h2>Concurrency model — share nothing, merge once</h2>
 * <ul>
 *   <li>The total round count is partitioned evenly across {@code threadCount} workers.</li>
 *   <li>Each worker owns its private {@link ReelSpinner}, {@link SpinEvaluationEngine},
 *       {@link WelfordAccumulator} and reusable stop-position buffer — zero shared mutable
 *       state inside the hot loop, therefore zero locks and zero cache-line contention.</li>
 *   <li>The immutable {@link GameConfiguration} is safely shared read-only by all workers.</li>
 *   <li>When all workers complete, their accumulators are merged on the calling thread
 *       using Chan et al.'s parallel variance formula (see {@link WelfordAccumulator#merge}).</li>
 * </ul>
 *
 * <h2>Memory profile</h2>
 * Memory usage is O(threads), independent of the round count: only one accumulator
 * (5 fields) per worker survives the loop. 10M or 10B rounds — same footprint.
 */
public final class SimulationRunner {

    private final GameConfiguration gameConfig;
    private final RandomNumberGenerator rng;

    /**
     * Creates a runner bound to a parsed game configuration and an RNG strategy.
     *
     * @param gameConfig Immutable game configuration (reels, paylines, paytable).
     * @param rng        RNG implementation; must be thread-safe when threadCount > 1
     *                   (e.g. {@link com.rubyplay.slot.rng.ThreadLocalRandomAdapter}).
     */
    public SimulationRunner(GameConfiguration gameConfig, RandomNumberGenerator rng) {
        this.gameConfig = Objects.requireNonNull(gameConfig, "GameConfiguration cannot be null");
        this.rng        = Objects.requireNonNull(rng, "RandomNumberGenerator cannot be null");
    }

    /**
     * Executes the full simulation and returns the aggregated statistics.
     *
     * @param simConfig Round count, thread count and model identifier.
     * @return Immutable {@link SimulationResult} with RTP, standard deviation and timings.
     */
    public SimulationResult run(SimulationConfig simConfig) {
        Objects.requireNonNull(simConfig, "SimulationConfig cannot be null");

        long start = System.nanoTime();
        WelfordAccumulator total = (simConfig.threadCount() == 1)
                ? runSingleThreaded(simConfig.totalRounds())
                : runConcurrent(simConfig);
        long elapsed = System.nanoTime() - start;

        return new SimulationResult(
                total.count(),
                simConfig.threadCount(),
                gameConfig.getBetCost(),
                simConfig.modelResource(),
                total.totalWagered(),
                total.totalWon(),
                total.mean(),
                total.variance(),
                total.stdDev(),
                elapsed);
    }

    /**
     * Single-threaded fast path — no executor overhead for threadCount == 1.
     */
    private WelfordAccumulator runSingleThreaded(long rounds) {
        return simulateRounds(rounds);
    }

    /**
     * Fans the workload out to a fixed thread pool and merges per-worker accumulators.
     */
    private WelfordAccumulator runConcurrent(SimulationConfig simConfig) {
        int threads = simConfig.threadCount();
        List<Callable<WelfordAccumulator>> tasks = new ArrayList<>(threads);

        long base      = simConfig.totalRounds() / threads;
        long remainder = simConfig.totalRounds() % threads;
        for (int t = 0; t < threads; t++) {
            // the first 'remainder' workers take one extra round so the split is exact
            long workerRounds = base + (t < remainder ? 1 : 0);
            if (workerRounds > 0) {
                tasks.add(() -> simulateRounds(workerRounds));
            }
        }

        WelfordAccumulator total = new WelfordAccumulator();
        try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
            List<Future<WelfordAccumulator>> futures = new ArrayList<>(tasks.size());
            for (Callable<WelfordAccumulator> task : tasks) {
                futures.add(executor.submit(task));
            }
            for (Future<WelfordAccumulator> future : futures) {
                total.merge(future.get());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Simulation interrupted before completion", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Simulation worker failed: " + e.getCause(), e.getCause());
        }
        return total;
    }

    /**
     * The hot loop executed by every worker thread — the true zero-allocation path.
     *
     * <p>Everything is created once per worker and reused across the whole batch:
     * the spinner, the engine, the accumulator, the stop-position buffer, the window
     * buffer and its {@link ArraySymbolGrid} view. A losing spin allocates nothing at all;
     * a winning spin allocates only the small {@code PaylineWin} records of its lines.</p>
     *
     * <p><b>Thread confinement invariant:</b> the buffers below are mutable and owned
     * exclusively by this worker — they must never leak out of this method.</p>
     *
     * @param rounds Number of rounds this worker simulates.
     * @return This worker's private accumulator with the batch statistics.
     */
    private WelfordAccumulator simulateRounds(long rounds) {
        ReelSpinner spinner          = new ReelSpinner(gameConfig, rng);
        SpinEvaluationEngine engine  = new SpinEvaluationEngine(gameConfig);
        WelfordAccumulator acc       = new WelfordAccumulator();
        long betCost                 = gameConfig.getBetCost();

        int[] stopBuffer             = new int[gameConfig.getColumns()];
        Symbol[][] windowBuffer      = new Symbol[gameConfig.getColumns()][gameConfig.getRows()];
        ArraySymbolGrid windowView   = new ArraySymbolGrid(windowBuffer);

        for (long i = 0; i < rounds; i++) {
            spinner.spinInto(windowBuffer, stopBuffer);
            acc.record(betCost, engine.evaluateTotalWin(windowView));
        }
        return acc;
    }
}
