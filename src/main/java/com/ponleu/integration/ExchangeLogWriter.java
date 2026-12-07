package com.ponleu.integration;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExchangeLogWriter {

    private final ExchangeLogRepository logs;

    public ExchangeLogWriter(ExchangeLogRepository logs) {
        this.logs = logs;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void write(ExchangeLog log) {
        logs.save(log);
    }
}
