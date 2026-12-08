package com.ponleu.model;

import com.ponleu.enums.DocumentType;

public record DecodedImage(DocumentType type, String contentType, byte[] content, String sha256) {
}
