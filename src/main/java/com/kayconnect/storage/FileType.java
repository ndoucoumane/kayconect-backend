package com.kayconnect.storage;

/**
 * Types de fichiers reconnus à partir de leur signature binaire (« magic numbers »).
 */
public enum FileType {
    JPEG("image/jpeg"),
    PNG("image/png"),
    WEBP("image/webp"),
    PDF("application/pdf");

    private final String mediaType;

    FileType(String mediaType) {
        this.mediaType = mediaType;
    }

    public String mediaType() {
        return mediaType;
    }
}
