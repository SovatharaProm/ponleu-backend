package com.ponleu.entity;

import com.ponleu.enums.ExchangeDirection;
import com.ponleu.enums.ExchangeOutcome;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "exchange_logs")
public class ExchangeLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false)
    private ExchangeDirection direction;

    @Column(name = "data_source_id", nullable = false)
    private Long sourceId;

    @Column(name = "transaction_id", nullable = false)
    private String transactionId;

    @Column(name = "record_reference")
    private String recordReference;

    @Column(name = "field_names", nullable = false)
    private String fieldNames;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false)
    private ExchangeOutcome outcome;

    @Generated
    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected ExchangeLog() {
    }

    public ExchangeLog(ExchangeDirection direction, Long sourceId, String transactionId, String recordReference, String fieldNames,
                       ExchangeOutcome outcome) {
        this.direction = direction;
        this.sourceId = sourceId;
        this.transactionId = transactionId;
        this.recordReference = recordReference;
        this.fieldNames = fieldNames;
        this.outcome = outcome;
    }

    public ExchangeDirection getDirection() {
        return direction;
    }

    public Long getSourceId() {
        return sourceId;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getRecordReference() {
        return recordReference;
    }

    public String getFieldNames() {
        return fieldNames;
    }

    public ExchangeOutcome getOutcome() {
        return outcome;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
