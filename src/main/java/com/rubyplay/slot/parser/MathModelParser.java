package com.rubyplay.slot.parser;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rubyplay.slot.model.GameConfiguration;
import com.rubyplay.slot.model.GridMatrix;
import com.rubyplay.slot.model.Payline;
import com.rubyplay.slot.model.Reel;
import com.rubyplay.slot.model.SlotCoordinate;
import com.rubyplay.slot.model.Symbol;
import com.rubyplay.slot.parser.dto.MathModelDto;
import com.rubyplay.slot.parser.dto.PaylineDto;
import com.rubyplay.slot.parser.dto.PositionDto;
import com.rubyplay.slot.parser.dto.SymbolDto;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Parser for slot game mathematical model JSON configurations (PAR Sheets).
 * <p>
 * Follows Single Responsibility Principle  and Dependency Inversion Principle
 * by delegating JSON deserialization to Jackson and translating DTOs into validated domain aggregates.
 * </p>
 */
public class MathModelParser {

    private final ObjectMapper objectMapper;

    public MathModelParser() {
        this(new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false));
    }

    public MathModelParser(ObjectMapper objectMapper) {
        this.objectMapper = Objects.requireNonNull(objectMapper, "ObjectMapper cannot be null");
    }

    /**
     * Parses a math model JSON from a String.
     */
    public GameConfiguration parse(String json) {
        Objects.requireNonNull(json, "JSON string cannot be null");
        return parse(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
    }

    /**
     * Parses a math model JSON from a File.
     */
    public GameConfiguration parse(File file) {
        Objects.requireNonNull(file, "File cannot be null");
        try (InputStream is = new FileInputStream(file)) {
            return parse(is);
        } catch (IOException e) {
            throw new IllegalArgumentException("Failed to read math model file: " + file.getAbsolutePath(), e);
        }
    }

    /**
     * Parses a math model JSON from a Path.
     */
    public GameConfiguration parse(Path path) {
        Objects.requireNonNull(path, "Path cannot be null");
        return parse(path.toFile());
    }

    /**
     * Parses a math model JSON from an InputStream.
     */
    public GameConfiguration parse(InputStream inputStream) {
        Objects.requireNonNull(inputStream, "InputStream cannot be null");
        try {
            MathModelDto dto = objectMapper.readValue(inputStream, MathModelDto.class);
            return convertToDomain(dto);
        } catch (IOException e) {
            throw new IllegalArgumentException("Failed to parse math model JSON: " + e.getMessage(), e);
        }
    }

    /**
     * Parses a math model JSON from a classpath resource.
     */
    public GameConfiguration parseFromResource(String resourcePath) {
        Objects.requireNonNull(resourcePath, "Resource path cannot be null");
        String normalizedPath = resourcePath.startsWith("/") ? resourcePath : "/" + resourcePath;
        try (InputStream is = getClass().getResourceAsStream(normalizedPath)) {
            if (is == null) {
                throw new IllegalArgumentException("Resource not found on classpath: " + resourcePath);
            }
            return parse(is);
        } catch (IOException e) {
            throw new IllegalArgumentException("Failed to load classpath resource: " + resourcePath, e);
        }
    }

    /**
     * Converts a validated DTO into an immutable {@link GameConfiguration} domain aggregate.
     */
    private GameConfiguration convertToDomain(MathModelDto dto) {
        validateDtoStructure(dto);

        int columns = dto.gameConfiguration().matrix().columns();
        int rows = dto.gameConfiguration().matrix().rows();
        GridMatrix matrix = new GridMatrix(columns, rows);
        long betCost = dto.gameConfiguration().betCost();

        List<Symbol> symbols = parseSymbols(dto.symbols());
        Map<String, Symbol> symbolRegistry = buildSymbolRegistry(symbols);
        List<Payline> paylines = parsePaylines(dto.paylines());
        List<Reel> reels = parseReels(dto.reelStrips(), columns, symbolRegistry);

        return new GameConfiguration(matrix, betCost, symbols, paylines, reels);
    }

    private void validateDtoStructure(MathModelDto dto) {
        Objects.requireNonNull(dto, "Parsed MathModelDto cannot be null");
        if (dto.gameConfiguration() == null) {
            throw new IllegalArgumentException("Missing 'game_configuration' block in JSON");
        }
        if (dto.gameConfiguration().matrix() == null) {
            throw new IllegalArgumentException("Missing 'matrix' definition in 'game_configuration'");
        }
    }

    private List<Symbol> parseSymbols(List<SymbolDto> symbolDtos) {
        if (symbolDtos == null || symbolDtos.isEmpty()) {
            throw new IllegalArgumentException("Math model must contain at least one symbol definition");
        }

        List<Symbol> symbols = new ArrayList<>(symbolDtos.size());
        for (SymbolDto sDto : symbolDtos) {
            String id = sDto.id();
            if (id == null || id.isBlank()) {
                throw new IllegalArgumentException("Symbol id cannot be null or blank");
            }
            String name = (sDto.name() != null && !sDto.name().isBlank()) ? sDto.name() : id;

            Map<Integer, Long> payouts = new HashMap<>();
            if (sDto.payouts() != null) {
                payouts.putAll(sDto.payouts());
            }
            if (sDto.payoutFor3() != null) {
                payouts.put(3, sDto.payoutFor3());
            }

            symbols.add(new Symbol(id, name, payouts, resolveWild(sDto), resolveScatter(sDto)));
        }
        return symbols;
    }

    /**
     * Resolves Wild semantics for a symbol. The explicit {@code is_wild} JSON flag is
     * authoritative; the ID-based convention ({@code WILD}/{@code W1}) is only a fallback
     * for legacy models that predate the flag. This is the single place in the codebase
     * where that convention lives.
     */
    private boolean resolveWild(SymbolDto dto) {
        if (dto.isWild() != null) {
            return dto.isWild();
        }
        return dto.id().equalsIgnoreCase("WILD") || dto.id().equalsIgnoreCase("W1");
    }

    /**
     * Resolves Scatter semantics for a symbol — same authority order as {@link #resolveWild}:
     * explicit {@code is_scatter} flag first, {@code SCA}/{@code SCATTER} naming as legacy fallback.
     */
    private boolean resolveScatter(SymbolDto dto) {
        if (dto.isScatter() != null) {
            return dto.isScatter();
        }
        return dto.id().equalsIgnoreCase("SCA") || dto.id().equalsIgnoreCase("SCATTER");
    }

    private Map<String, Symbol> buildSymbolRegistry(List<Symbol> symbols) {
        Map<String, Symbol> registry = new HashMap<>();
        for (Symbol s : symbols) {
            registry.put(s.getId().toUpperCase(), s);
        }
        return registry;
    }

    private List<Payline> parsePaylines(List<PaylineDto> paylineDtos) {
        if (paylineDtos == null || paylineDtos.isEmpty()) {
            throw new IllegalArgumentException("Math model must contain at least one payline definition");
        }

        List<Payline> paylines = new ArrayList<>(paylineDtos.size());
        for (PaylineDto pDto : paylineDtos) {
            List<SlotCoordinate> coordinates = new ArrayList<>();
            if (pDto.positions() != null) {
                for (PositionDto pos : pDto.positions()) {
                    coordinates.add(SlotCoordinate.of(pos.column(), pos.row()));
                }
            }
            paylines.add(new Payline(pDto.id(), pDto.name(), coordinates));
        }
        return paylines;
    }

    private List<Reel> parseReels(Map<String, List<String>> rawReels, int columns, Map<String, Symbol> symbolRegistry) {
        if (rawReels == null || rawReels.isEmpty()) {
            throw new IllegalArgumentException("Math model must contain 'reel_strips'");
        }

        List<Reel> reels = new ArrayList<>(columns);
        for (int col = 0; col < columns; col++) {
            String colKey = String.valueOf(col);
            List<String> rawStrip = rawReels.get(colKey);
            if (rawStrip == null || rawStrip.isEmpty()) {
                throw new IllegalArgumentException(
                        String.format("Missing or empty reel strip for column %d (key '%s')", col, colKey));
            }

            List<Symbol> stripSymbols = new ArrayList<>(rawStrip.size());
            for (int i = 0; i < rawStrip.size(); i++) {
                String symId = rawStrip.get(i);
                Symbol sym = symbolRegistry.get(symId.toUpperCase());
                if (sym == null) {
                    throw new IllegalArgumentException(
                            String.format("Unknown symbol ID '%s' on reel %d at index %d", symId, col, i));
                }
                stripSymbols.add(sym);
            }
            reels.add(new Reel(col, stripSymbols));
        }
        return reels;
    }
}
