package com.ponleu.enums;

import java.util.Arrays;
import java.util.Optional;

public enum SourceCode {
    MLVT,
    IDPOOR;

    public static Optional<SourceCode> parse(String value) {
        return Arrays.stream(values()).filter(code -> code.name().equals(value)).findFirst();
    }
}
