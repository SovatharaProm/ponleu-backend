package com.ponleu.entity;

import com.ponleu.enums.DocumentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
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

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "image_id", nullable = false)
    private Image image;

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

    public void replace(Image image, OffsetDateTime receivedAt) {
        this.image = image;
        this.receivedAt = receivedAt;
    }

    public boolean holds(String sha256) {
        return image != null && image.getSha256().equals(sha256);
    }

    public DocumentType getType() {
        return type;
    }

    public Image getImage() {
        return image;
    }
}
