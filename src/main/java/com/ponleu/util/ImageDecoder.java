package com.ponleu.util;

import com.ponleu.dto.request.ImagePayload;
import com.ponleu.dto.response.FieldViolation;
import com.ponleu.enums.DocumentType;
import com.ponleu.exception.RecordRejectedException;
import com.ponleu.model.DecodedImage;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

public final class ImageDecoder {

    public static final int MAX_BYTES = 2 * 1024 * 1024;

    private static final String JPEG = "image/jpeg";
    private static final String PNG = "image/png";
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    private ImageDecoder() {
    }

    public static Optional<DecodedImage> decode(DocumentType type, ImagePayload payload, String field) {
        if (payload == null) {
            return Optional.empty();
        }
        byte[] content;
        try {
            content = Base64.getMimeDecoder().decode(payload.data());
        } catch (IllegalArgumentException exception) {
            throw rejected(field, "must be valid base64");
        }
        if (content.length == 0 || content.length > MAX_BYTES) {
            throw rejected(field, "must be between 1 byte and 2 MB");
        }
        if (!matches(content, payload.contentType())) {
            throw rejected(field, "content does not match " + payload.contentType());
        }
        return Optional.of(new DecodedImage(type, payload.contentType(), content, Hashing.sha256Hex(content)));
    }

    public static boolean matches(byte[] content, String contentType) {
        byte[] signature = JPEG.equals(contentType) ? JPEG_SIGNATURE : PNG.equals(contentType) ? PNG_SIGNATURE : null;
        return signature != null && content.length >= signature.length
                && Arrays.equals(content, 0, signature.length, signature, 0, signature.length);
    }

    private static RecordRejectedException rejected(String field, String message) {
        return new RecordRejectedException(List.of(new FieldViolation(field, message)));
    }
}
