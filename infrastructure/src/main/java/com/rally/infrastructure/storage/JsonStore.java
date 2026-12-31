package com.rally.infrastructure.storage;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Single file read/write path for all JSON storage: pretty printing, UTF-8, parent directory
 * creation, and logged (never silently swallowed) errors.
 */
@Singleton
public final class JsonStore {

    private final Gson gson;
    private final Logger logger;

    @Inject
    public JsonStore(Gson gson, Logger logger) {
        this.gson = gson;
        this.logger = logger;
    }

    public <T> T loadOrDefault(Path file, Class<T> type, Supplier<T> fallback) {
        Optional<JsonElement> parsed = readElement(file);
        if (parsed.isEmpty()) {
            return fallback.get();
        }
        try {
            T value = gson.fromJson(parsed.get(), type);
            return value == null ? fallback.get() : value;
        } catch (JsonParseException e) {
            logger.log(Level.WARNING, "Unparsable JSON in " + file + ": " + e.getMessage(), e);
            return fallback.get();
        }
    }

    public <T> T loadOrDefault(Path file, java.lang.reflect.Type type, Supplier<T> fallback) {
        Optional<JsonElement> parsed = readElement(file);
        if (parsed.isEmpty()) {
            return fallback.get();
        }
        try {
            T value = gson.fromJson(parsed.get(), type);
            return value == null ? fallback.get() : value;
        } catch (JsonParseException e) {
            logger.log(Level.WARNING, "Unparsable JSON in " + file + ": " + e.getMessage(), e);
            return fallback.get();
        }
    }

    public boolean write(Path file, Object value) {
        if (file.getParent() != null) {
            try {
                Files.createDirectories(file.getParent());
            } catch (IOException e) {
                logger.log(
                        Level.WARNING,
                        "Cannot create directory for " + file + ": " + e.getMessage(),
                        e);
                return false;
            }
        }
        try {
            Files.writeString(file, gson.toJson(value), StandardCharsets.UTF_8);
            return true;
        } catch (IOException e) {
            logger.log(Level.WARNING, "Cannot write " + file + ": " + e.getMessage(), e);
            return false;
        }
    }

    public boolean delete(Path file) {
        try {
            return Files.deleteIfExists(file);
        } catch (IOException e) {
            logger.log(Level.WARNING, "Cannot delete " + file + ": " + e.getMessage(), e);
            return false;
        }
    }

    private Optional<JsonElement> readElement(Path file) {
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        String raw;
        try {
            raw = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            logger.log(Level.WARNING, "Cannot read " + file + ": " + e.getMessage(), e);
            return Optional.empty();
        }
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        try {
            JsonElement element = gson.fromJson(raw, JsonElement.class);
            return element == null || element.isJsonNull()
                    ? Optional.empty()
                    : Optional.of(element);
        } catch (JsonParseException e) {
            logger.log(Level.WARNING, "Unparsable JSON in " + file + ": " + e.getMessage(), e);
            return Optional.empty();
        }
    }
}
