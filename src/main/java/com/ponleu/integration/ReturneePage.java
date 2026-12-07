package com.ponleu.integration;

import com.ponleu.ingestion.ReturneeRecord;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record ReturneePage(@NotNull List<@NotNull @Valid ReturneeRecord> data, @NotNull @Valid Pagination pagination) {

    public record Pagination(boolean hasMore, String nextCursor) {
    }
}
