package com.rubyplay.slot;

import com.rubyplay.slot.model.GameConfiguration;
import com.rubyplay.slot.parser.MathModelParser;
import com.rubyplay.slot.report.SimulationReportFormatter;
import com.rubyplay.slot.rng.ThreadLocalRandomAdapter;
import com.rubyplay.slot.simulation.SimulationConfig;
import com.rubyplay.slot.simulation.SimulationResult;
import com.rubyplay.slot.simulation.SimulationRunner;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Command-line entry point of the slot machine simulator.
 *
 * <pre>
 * Usage: java -jar slot-machine-simulator.jar [options]
 *
 *   --rounds  &lt;N&gt;      number of rounds to simulate       (default: 10,000,000)
 *   --threads &lt;N&gt;      number of worker threads           (default: CPU cores)
 *   --model   &lt;path&gt;   math model JSON: a file path or a
 *                      classpath resource name            (default: rubyplay_math_model.json)
 *   --help             print this help and exit
 * </pre>
 *
 * <p>The class is deliberately thin: it only parses arguments, wires collaborators
 * together and prints the report. All domain logic lives in the engine and
 * simulation packages, keeping the CLI trivially replaceable (e.g. by a REST facade).</p>
 */
public final class SlotSimulatorApp {

    /** Process exit code for invalid command-line usage. */
    private static final int EXIT_USAGE_ERROR = 2;
    /** Process exit code for a runtime failure (unreadable model, worker crash). */
    private static final int EXIT_RUNTIME_ERROR = 1;

    private SlotSimulatorApp() {
        // static entry point only
    }

    public static void main(String[] args) {
        CliOptions options;
        try {
            options = CliOptions.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
            System.err.println();
            System.err.println(CliOptions.usage());
            System.exit(EXIT_USAGE_ERROR);
            return;
        }

        if (options.helpRequested()) {
            System.out.println(CliOptions.usage());
            return;
        }

        try {
            runSimulation(options);
        } catch (Exception e) {
            System.err.println("Simulation failed: " + e.getMessage());
            System.exit(EXIT_RUNTIME_ERROR);
        }
    }

    /**
     * Loads the model, executes the simulation and prints the final report.
     */
    private static void runSimulation(CliOptions options) {
        System.out.printf("Loading math model '%s'...%n", options.model());
        GameConfiguration gameConfig = loadModel(options.model());
        System.out.printf("Model loaded: %s, %d symbols, %d paylines, bet=%d%n",
                gameConfig.getMatrix(), gameConfig.getSymbols().size(),
                gameConfig.getPaylines().size(), gameConfig.getBetCost());

        SimulationConfig simConfig = new SimulationConfig(
                options.rounds(), options.threads(), options.model());

        System.out.printf("Simulating %,d rounds on %d thread(s)...%n%n",
                simConfig.totalRounds(), simConfig.threadCount());

        SimulationRunner runner = new SimulationRunner(gameConfig, ThreadLocalRandomAdapter.getInstance());
        SimulationResult result = runner.run(simConfig);

        System.out.println(new SimulationReportFormatter().format(result));
    }

    /**
     * Resolves the model argument as a filesystem path first, then as a classpath resource.
     * This lets users run the bundled models by name and their own experiments by path.
     */
    private static GameConfiguration loadModel(String model) {
        MathModelParser parser = new MathModelParser();
        Path path = Path.of(model);
        if (Files.isRegularFile(path)) {
            return parser.parse(path);
        }
        return parser.parseFromResource(model);
    }

    /**
     * Immutable holder of parsed command-line options.
     *
     * @param rounds        Number of rounds to simulate.
     * @param threads       Worker thread count.
     * @param model         Math model file path or classpath resource name.
     * @param helpRequested Whether {@code --help} was passed.
     */
    record CliOptions(long rounds, int threads, String model, boolean helpRequested) {

        private static final long DEFAULT_ROUNDS = SimulationConfig.DEFAULT_ROUNDS;
        private static final String DEFAULT_MODEL = "rubyplay_math_model.json";

        /**
         * Parses raw CLI arguments, failing fast with a descriptive message on misuse.
         */
        static CliOptions parse(String[] args) {
            long rounds  = DEFAULT_ROUNDS;
            int threads  = Runtime.getRuntime().availableProcessors();
            String model = DEFAULT_MODEL;

            for (int i = 0; i < args.length; i++) {
                switch (args[i]) {
                    case "--help", "-h" -> {
                        return new CliOptions(rounds, threads, model, true);
                    }
                    case "--rounds"  -> rounds  = parseLong(requireValue(args, i++), "--rounds");
                    case "--threads" -> threads = (int) parseLong(requireValue(args, i++), "--threads");
                    case "--model"   -> model   = requireValue(args, i++);
                    default -> throw new IllegalArgumentException("Unknown option: " + args[i]);
                }
            }

            if (rounds <= 0) {
                throw new IllegalArgumentException("--rounds must be positive, got: " + rounds);
            }
            if (threads <= 0) {
                throw new IllegalArgumentException("--threads must be positive, got: " + threads);
            }
            return new CliOptions(rounds, threads, model, false);
        }

        private static String requireValue(String[] args, int flagIndex) {
            if (flagIndex + 1 >= args.length) {
                throw new IllegalArgumentException("Missing value for option " + args[flagIndex]);
            }
            return args[flagIndex + 1];
        }

        private static long parseLong(String value, String flag) {
            try {
                // allow 10_000_000 and 10,000,000 spellings for convenience
                return Long.parseLong(value.replace("_", "").replace(",", ""));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Value of " + flag + " is not a number: " + value);
            }
        }

        static String usage() {
            return """
                   Slot Machine Simulator - statistical RTP & volatility prover

                   Usage: java -jar slot-machine-simulator.jar [options]

                     --rounds  <N>     number of rounds to simulate      (default: 10,000,000)
                     --threads <N>     number of worker threads          (default: CPU cores)
                     --model   <path>  math model JSON: file path or
                                       classpath resource name           (default: rubyplay_math_model.json)
                     --help, -h        print this help and exit

                   Examples:
                     java -jar slot-machine-simulator.jar
                     java -jar slot-machine-simulator.jar --rounds 50_000_000 --threads 8
                     java -jar slot-machine-simulator.jar --model C:\\models\\my_model.json""";
        }
    }
}
