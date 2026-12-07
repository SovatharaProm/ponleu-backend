package com.ponleu.dataset;

import java.util.UUID;

final class DatasetTransactionIds {

    private static final String PREFIX = "DATASET-";

    private DatasetTransactionIds() {
    }

    static String next() {
        return PREFIX + UUID.randomUUID();
    }
}
