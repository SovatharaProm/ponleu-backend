package com.ponleu.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.data.domain.Page;

public record PageMeta(
        @JsonProperty("current_page") int currentPage,
        @JsonProperty("per_page") int perPage,
        @JsonProperty("total") long total,
        @JsonProperty("last_page") int lastPage,
        @JsonProperty("from") Long from,
        @JsonProperty("to") Long to) {

    public static PageMeta of(Page<?> page) {
        int currentPage = page.getNumber() + 1;
        long first = (long) page.getNumber() * page.getSize() + 1;
        boolean empty = page.getNumberOfElements() == 0;
        return new PageMeta(currentPage, page.getSize(), page.getTotalElements(), lastPage(page),
                empty ? null : first, empty ? null : first + page.getNumberOfElements() - 1);
    }

    static int lastPage(Page<?> page) {
        return Math.max(1, page.getTotalPages());
    }
}
