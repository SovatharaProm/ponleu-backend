package com.ponleu.dataset;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Optional;

record DatasetCursor(OffsetDateTime updatedAt, String returneeId) {

    private static final char SEPARATOR = '|';

    static Optional<DatasetCursor> parse(String value) {
        if (value == null) {
            return Optional.empty();
        }
        int separator = value.indexOf(SEPARATOR);
        try {
            if (separator < 0) {
                throw new DateTimeParseException("No separator", value, 0);
            }
            return Optional.of(new DatasetCursor(OffsetDateTime.parse(value.substring(0, separator)), value.substring(separator + 1)));
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("Cursor '" + value + "' was not written by the dataset feed. "
                    + "Clear the MLVT checkpoint cursor to read the dataset from the start", exception);
        }
    }

    String encode() {
        return updatedAt.toInstant().toString() + SEPARATOR + returneeId;
    }
}
