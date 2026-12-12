package com.ponleu.util;

import java.util.Arrays;
import java.util.Optional;

public final class Enums {

    private Enums() {
    }

    public static <E extends Enum<E>> Optional<E> parse(Class<E> type, String value) {
        if (value == null) {
            return Optional.empty();
        }
        return Arrays.stream(type.getEnumConstants()).filter(constant -> constant.name().equals(value.strip())).findFirst();
    }
}
