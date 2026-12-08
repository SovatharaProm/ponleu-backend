package com.ponleu.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public final class Hashing {

    private static final String FIELD_SEPARATOR = "\u001f";

    private Hashing() {
    }

    public static String sha256Hex(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public static String contentHash(List<?> values) {
        String canonical = values.stream().map(value -> Objects.toString(value, "")).collect(Collectors.joining(FIELD_SEPARATOR));
        return sha256Hex(canonical.getBytes(StandardCharsets.UTF_8));
    }
}
