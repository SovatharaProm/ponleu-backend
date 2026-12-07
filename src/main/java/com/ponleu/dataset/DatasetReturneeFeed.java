package com.ponleu.dataset;

import com.ponleu.integration.Received;
import com.ponleu.integration.ReturneeFeed;
import com.ponleu.integration.ReturneePage;
import com.ponleu.source.SourceSystem;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.springframework.data.domain.Limit;

public class DatasetReturneeFeed implements ReturneeFeed {

    private final MlvtReturneeRepository returnees;
    private final int pageSize;

    public DatasetReturneeFeed(MlvtReturneeRepository returnees, int pageSize) {
        this.returnees = returnees;
        this.pageSize = pageSize;
    }

    @Override
    public Received<ReturneePage> fetch(SourceSystem mlvt, String cursor, LocalDate fromDate) {
        Limit oneExtra = Limit.of(pageSize + 1);
        List<MlvtReturnee> rows = DatasetCursor.parse(cursor)
                .map(position -> returnees.findAfter(position.updatedAt(), position.returneeId(), oneExtra))
                .orElseGet(() -> returnees.findReturnedSince(Objects.requireNonNullElse(fromDate, LocalDate.EPOCH), oneExtra));
        boolean hasMore = rows.size() > pageSize;
        List<MlvtReturnee> page = hasMore ? rows.subList(0, pageSize) : rows;
        String nextCursor = page.isEmpty() ? cursor : page.getLast().position().encode();
        return new Received<>(DatasetTransactionIds.next(),
                new ReturneePage(page.stream().map(MlvtReturnee::toRecord).toList(), new ReturneePage.Pagination(hasMore, nextCursor)));
    }
}
