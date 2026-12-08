package com.ponleu.util;

import java.util.Arrays;
import java.util.stream.Collectors;

public final class Masking {

    private static final int VISIBLE_SUFFIX = 3;

    private Masking() {
    }

    public static String maskName(String name) {
        if (name == null || name.isBlank()) {
            return name;
        }
        return Arrays.stream(name.strip().split("\\s+"))
                .map(Masking::maskWord)
                .collect(Collectors.joining(" "));
    }

    private static String maskWord(String word) {
        int[] codePoints = word.codePoints().toArray();
        return new String(codePoints, 0, 1) + "*".repeat(codePoints.length - 1);
    }

    public static String maskUnless(boolean reveal, String value) {
        return reveal ? value : mask(value);
    }

    public static String maskNameUnless(boolean reveal, String name) {
        return reveal ? name : maskName(name);
    }

    public static String mask(String value) {
        if (value == null) {
            return null;
        }
        if (value.length() <= VISIBLE_SUFFIX) {
            return "*".repeat(value.length());
        }
        return "*".repeat(value.length() - VISIBLE_SUFFIX) + value.substring(value.length() - VISIBLE_SUFFIX);
    }
}
