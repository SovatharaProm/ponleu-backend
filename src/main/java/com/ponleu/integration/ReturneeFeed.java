package com.ponleu.integration;

import com.ponleu.source.SourceSystem;
import java.time.LocalDate;

public interface ReturneeFeed {

    String SERVICE = "mlvt.returnees";

    Received<ReturneePage> fetch(SourceSystem mlvt, String cursor, LocalDate fromDate);
}
