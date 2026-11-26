package com.sujog.adapter.ocr;

public interface OcrEngine {

    String extractText(byte[] image, String filename);
}
