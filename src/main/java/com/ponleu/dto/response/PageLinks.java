package com.ponleu.dto.response;

import com.ponleu.model.ListQuery;
import org.springframework.data.domain.Page;

public record PageLinks(String first, String last, String prev, String next) {

    public static PageLinks of(Page<?> page, ListQuery query) {
        int current = page.getNumber() + 1;
        int last = PageMeta.lastPage(page);
        return new PageLinks(query.pageLink(1), query.pageLink(last),
                current > 1 ? query.pageLink(current - 1) : null,
                current < last ? query.pageLink(current + 1) : null);
    }
}
