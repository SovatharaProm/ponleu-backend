package com.ponleu.entity;

import com.ponleu.enums.DocumentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "person_documents")
public class PersonDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "mlvt_returnee_id", nullable = false, updatable = false)
    private Long returneeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, updatable = false)
    private DocumentType type;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private int sizeBytes;

    @Column(name = "sha256", nullable = false)
    private String sha256;

    @Column(name = "content_encrypted", nullable = false)
    private byte[] contentEncrypted;

    @Column(name = "received_at", nullable = false)
    private OffsetDateTime receivedAt;

    @Column(name = "delete_after")
    private OffsetDateTime deleteAfter;

    protected PersonDocument() {
    }

    public PersonDocument(Long returneeId, DocumentType type) {
        this.returneeId = returneeId;
        this.type = type;
    }

    public void replace(String contentType, int sizeBytes, String sha256, byte[] contentEncrypted, OffsetDateTime receivedAt) {
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.sha256 = sha256;
        this.contentEncrypted = contentEncrypted;
        this.receivedAt = receivedAt;
    }

    public DocumentType getType() {
        return type;
    }

    public String getContentType() {
        return contentType;
    }

    public String getSha256() {
        return sha256;
    }

    public byte[] getContentEncrypted() {
        return contentEncrypted;
    }
}
