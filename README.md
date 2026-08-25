# Slot Machine Simulator

A high-performance, command-line slot game simulation engine in Core Java 21.
It loads a PAR-sheet math model (JSON), simulates **10,000,000 game rounds** concurrently,
and statistically proves the game's **Return to Player (RTP)** and **Standard Deviation**.

## Game Rules (from the PAR sheet)

* 3×3 matrix, 3 independent reel strips (61 / 58 / 54 symbols).
* **5 paylines**: top, middle, bottom rows + both diagonals.
* Pays for **3 of a kind** of the same symbol on a payline, evaluated left to right.
* **W1 (Wild)** substitutes for every symbol except Scatter.
* **SCA (Scatter)**: 3 scatters *anywhere* on the picture pay 200, independent of paylines.
* Every round costs **10 credits** (covers all 5 lines).

| Symbol | W1 | H1 | H2 | H3 | L1 | L2 | L3 | L4 | SCA |
|---|---|---|---|---|---|---|---|---|---|
| Pays ×3 | 2000 | 800 | 500 | 80 | 50 | 20 | 15 | 10 | 200 |

**Theoretical RTP: 93.35809 %** (191,052 total stop combinations).

## Requirements

* JDK 21+
* Maven 3.8+

## Build

```bash
mvn clean package
```

This compiles, runs the full unit-test suite, and produces a self-contained (fat) jar
via `maven-shade-plugin`:

```
target/slot-machine-simulator-1.0.0-SNAPSHOT.jar
```

## Run

```bash
java -jar target/slot-machine-simulator-1.0.0-SNAPSHOT.jar
```

### CLI options

| Option | Default | Description |
|---|---|---|
| `--rounds <N>` | `10,000,000` | Number of rounds to simulate (`10_000_000` spelling accepted) |
| `--threads <N>` | CPU cores | Worker thread count |
| `--model <path>` | `rubyplay_math_model.json` | Math model JSON — a file path or a bundled classpath resource |
| `--help`, `-h` | | Print usage |

Examples:

```bash
java -jar target/slot-machine-simulator-1.0.0-SNAPSHOT.jar --rounds 50_000_000 --threads 8
java -jar target/slot-machine-simulator-1.0.0-SNAPSHOT.jar --model math_model.json   # bundled demo model
java -jar target/slot-machine-simulator-1.0.0-SNAPSHOT.jar --model C:\models\my_model.json
```

## Test

```bash
mvn test
```

Tests cover the domain models, the PAR-sheet parser, RNG adapters, and — most importantly —
the spin evaluation math (wild substitution, scatter counting, multi-line wins) using a
deterministic RNG for full reproducibility.

## Simulation Results (pinned)

10,000,000 rounds, 20 threads, `rubyplay_math_model.json`:

```
+--------------------------------------------------------------+
|                SLOT MACHINE SIMULATION REPORT                |
+--------------------------------------------------------------+
| Math model           : rubyplay_math_model.json              |
| Rounds simulated     : 10,000,000                            |
| Worker threads       : 20                                    |
| Bet per round        : 10 credits                            |
+--------------------------------------------------------------+
| Total wagered        : 100,000,000 credits                   |
| Total returned       : 93,079,425 credits                    |
| RTP                  : 93.0794 %                             |
| RTP 95% CI           : [92.7789 %; 93.3800 %]                |
| Mean win / round     : 9.3079 credits                        |
| Std deviation (win)  : 48.4947 credits                       |
| Volatility (per bet) : 4.8495                                |
+--------------------------------------------------------------+
| Execution time       : 211 ms                                |
| Throughput           : 47,281,793 spins/s                    |
+--------------------------------------------------------------+
```

The theoretical RTP (93.35809 %) falls inside (or within a fraction of a percentage point of)
the 95% confidence interval of every run — exactly the behaviour expected of an unbiased
Monte-Carlo estimator whose 1-sigma spread at 10M rounds is ~0.15 percentage points.

### Performance

The hot loop is allocation-free: reels are pre-resolved into flat arrays, each worker reuses
one window buffer and one stop buffer, and the bulk evaluation path returns a plain `long`
without materialising result objects. Measured effect of this design (same machine, JDK 21):

| Metric (5M rounds, 1 thread) | naive object path | zero-allocation path |
|---|---|---|
| Throughput | ~750K spins/s | **~8.3M spins/s (11×)** |
| Young-GC pauses | 56 | **0** |
| Garbage per spin | ~7.5 KB | **~0 B** |

**Exact validation:** exhaustively enumerating all 61 × 58 × 54 = 191,052 stop combinations
through the evaluation engine yields RTP = **0.9335809099** — matching the PAR sheet to
10 decimal places, which proves the engine implements the math model exactly. The same
enumeration gives the exact per-round standard deviation **48.6763 credits** (volatility 4.87
per bet) and a hit frequency of **13.32%** (12.38% line wins, 1.06% scatter) — every simulated
run brackets these values. The Monte-Carlo simulation then confirms the statistical behaviour
(variance, convergence) on top of the exact proof; this enumeration also runs as a unit test.

## Architecture

```
com.rubyplay.slot
├── SlotSimulatorApp          CLI entry point (arg parsing + wiring only)
├── model/                    Immutable domain: Symbol, Reel, Payline, Paytable,
│                             GridMatrix, SlotCoordinate, GridOutcome, GameConfiguration
├── parser/                   Jackson-based PAR-sheet JSON parser (DTO → validated domain)
├── rng/                      RandomNumberGenerator abstraction
│                             + ThreadLocalRandomAdapter (lock-free, per-thread seeds)
│                             + DeterministicRng (reproducible tests)
├── engine/                   ReelSpinner (stops → grid) and SpinEvaluationEngine
│                             (paylines, wild substitution, scatters) → SpinResult
├── simulation/               SimulationRunner (share-nothing concurrency),
│                             WelfordAccumulator (streaming mean/variance, O(1) memory),
│                             SimulationConfig, SimulationResult
└── report/                   SimulationReportFormatter (locale-stable text report)
```

### Key design decisions

* **No hardcoded 3×3** — matrix size, paylines, symbols and strips all come from the JSON model;
  a 5×4 game with 20 paylines runs on the same engine.
* **Data owns the semantics** — Wild/Scatter roles are declared in the model
  (`"is_wild": true`, `"is_scatter": true`); legacy ID-naming (`W1`, `SCA`) works as a
  documented fallback. Malformed models (duplicate IDs, two Wilds) fail fast at load time.
* **Share-nothing concurrency** — each worker thread owns its spinner, engine and accumulator;
  the only synchronization point is the final merge. No locks, no contention in the hot loop.
* **`ThreadLocalRandom`** — per-thread seeds eliminate the CAS contention of a shared `Random`.
* **Welford's online algorithm** (Knuth TAOCP vol. 2) with **Chan et al.'s parallel merge** —
  streaming mean/variance in O(1) memory, numerically stable at 10M+ samples, no stored results.
* **RNG behind an interface** — the engine is testable with a deterministic sequence and
  swappable to a certified RNG without touching game logic.
