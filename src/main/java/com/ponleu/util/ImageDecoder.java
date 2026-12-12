package com.ponleu.util;

import java.util.Arrays;

public final class ImageDecoder {

    private static final String JPEG = "image/jpeg";
    private static final String PNG = "image/png";
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    private ImageDecoder() {
    }

    public static boolean matches(byte[] content, String contentType) {
        byte[] signature = JPEG.equals(contentType) ? JPEG_SIGNATURE : PNG.equals(contentType) ? PNG_SIGNATURE : null;
        return signature != null && content.length >= signature.length
                && Arrays.equals(content, 0, signature.length, signature, 0, signature.length);
    }
}
