package com.fabiomartins.accountguard.device.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Browser signals kept only as one SHA-256 hash per component, never as raw values.
 * Components are compared one by one, so a browser update that changes a single
 * component does not make the device look new.
 */
public record Fingerprint(Map<String, String> componentHashes) {

    public Fingerprint {
        componentHashes = Map.copyOf(componentHashes);
    }

    public static Fingerprint of(Map<String, String> rawComponents) {
        Map<String, String> hashes = new LinkedHashMap<>();
        rawComponents.forEach((name, value) -> {
            if (value != null && !value.isBlank()) {
                hashes.put(name, sha256(value));
            }
        });
        return new Fingerprint(hashes);
    }

    public boolean isEmpty() {
        return componentHashes.isEmpty();
    }

    /**
     * Share of components present in both fingerprints that are equal, from 0 to 1.
     * Fingerprints with fewer than {@code minimumShared} components in common score 0.
     */
    public double similarity(Fingerprint other, int minimumShared) {
        int shared = 0;
        int equal = 0;
        for (Map.Entry<String, String> component : componentHashes.entrySet()) {
            String otherHash = other.componentHashes.get(component.getKey());
            if (otherHash != null) {
                shared++;
                if (Objects.equals(component.getValue(), otherHash)) {
                    equal++;
                }
            }
        }
        return shared < minimumShared ? 0 : (double) equal / shared;
    }

    /** Every listed component must be present in both fingerprints and be equal. */
    public boolean sharesAll(Fingerprint other, Set<String> components) {
        return components.stream().allMatch(component -> {
            String hash = componentHashes.get(component);
            return hash != null && hash.equals(other.componentHashes.get(component));
        });
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is always available", impossible);
        }
    }
}
