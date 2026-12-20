package com.fabiomartins.accountguard.notification.contract;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Reads an example message from the repository's {@code contracts} folder, shared by the
 * producer and the consumers of a topic. Tests run from the module folder.
 */
public final class EventContract {

    private static final Path CONTRACTS = Path.of("..", "contracts");
    private static final ObjectMapper JSON = new ObjectMapper();

    private EventContract() {
    }

    public static byte[] bytes(String topic) {
        try {
            return Files.readAllBytes(CONTRACTS.resolve(topic + ".json"));
        } catch (IOException missing) {
            throw new UncheckedIOException("Contract not found for topic " + topic, missing);
        }
    }

    public static JsonNode tree(String topic) {
        try {
            return JSON.readTree(bytes(topic));
        } catch (IOException invalid) {
            throw new UncheckedIOException("Contract is not valid JSON: " + topic, invalid);
        }
    }

    public static JsonNode tree(byte[] json) {
        try {
            return JSON.readTree(json);
        } catch (IOException invalid) {
            throw new UncheckedIOException("Message is not valid JSON", invalid);
        }
    }
}
