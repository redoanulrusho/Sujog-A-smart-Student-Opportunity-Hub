package com.sujog.ingestion;

public record UploadedNotice(byte[] bytes, String filename, String contentType) {
}
