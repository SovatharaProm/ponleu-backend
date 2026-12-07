package com.ponleu.integration;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "exchange_logs")
public class ExchangeLog {

    private static final int MAX_ERROR_LENGTH = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "log_id")
    private Long id;

    @Column(name = "source_id", nullable = false)
    private Long sourceId;

    @Column(name = "event_id")
    private Long eventId;

    @Column(name = "correlation_id", nullable = false)
    private String correlationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false)
    private ExchangeDirection direction;

    @Column(name = "service_name", nullable = false)
    private String serviceName;

    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(name = "response_time_ms")
    private Integer responseTimeMs;

    @Enumerated(EnumType.STRING)
    @Column(name = "exchange_status", nullable = false)
    private ExchangeStatus status;

    @Column(name = "record_count")
    private Integer recordCount;

    @Column(name = "error_message")
    private String errorMessage;

    protected ExchangeLog() {
    }

    public ExchangeLog(Long sourceId, Long eventId, String correlationId, ExchangeDirection direction, String serviceName,
                       Integer httpStatus, long responseTimeMs, ExchangeStatus status, Integer recordCount, String errorMessage) {
        this.sourceId = sourceId;
        this.eventId = eventId;
        this.correlationId = correlationId;
        this.direction = direction;
        this.serviceName = serviceName;
        this.httpStatus = httpStatus;
        this.responseTimeMs = (int) Math.min(responseTimeMs, Integer.MAX_VALUE);
        this.status = status;
        this.recordCount = recordCount;
        this.errorMessage = errorMessage == null || errorMessage.length() <= MAX_ERROR_LENGTH ? errorMessage : errorMessage.substring(0, MAX_ERROR_LENGTH);
    }
}
