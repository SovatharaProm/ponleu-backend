package com.ponleu.integration;

import com.ponleu.source.SourceSystem;
import java.time.LocalDate;

public class CamdxReturneeFeed implements ReturneeFeed {

    private final CamdxGateway gateway;
    private final CamdxProperties properties;

    public CamdxReturneeFeed(CamdxGateway gateway, CamdxProperties properties) {
        this.gateway = gateway;
        this.properties = properties;
    }

    @Override
    public Received<ReturneePage> fetch(SourceSystem mlvt, String cursor, LocalDate fromDate) {
        return gateway.get(mlvt, null, SERVICE, uri -> {
            uri.path(properties.mlvtReturneesPath()).queryParam("limit", properties.pageSize());
            if (cursor != null) {
                uri.queryParam("cursor", cursor);
            }
            if (fromDate != null) {
                uri.queryParam("fromDate", fromDate);
            }
            return uri.build();
        }, ReturneePage.class, page -> page.data().size());
    }
}
