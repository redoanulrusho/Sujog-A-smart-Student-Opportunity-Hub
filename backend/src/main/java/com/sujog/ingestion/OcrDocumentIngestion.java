package com.sujog.ingestion;

import com.sujog.adapter.ocr.OcrEngine;
import com.sujog.domain.SourceKind;
import com.sujog.web.error.ApiException;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Component
public class OcrDocumentIngestion extends IngestionTemplate<UploadedNotice> {

    private final OcrEngine ocr;
    private final NoticeTextParser parser;

    public OcrDocumentIngestion(OcrEngine ocr, NoticeTextParser parser) {
        this.ocr = ocr;
        this.parser = parser;
    }

    @Override
    protected void validate(UploadedNotice input) {
        if (input.bytes() == null || input.bytes().length == 0) {
            throw ApiException.badRequest("The file is empty");
        }
    }

    @Override
    protected RawContent extract(UploadedNotice input) {
        String name = input.filename() == null ? "" : input.filename().toLowerCase(Locale.ROOT);
        boolean plain = name.endsWith(".txt") || "text/plain".equalsIgnoreCase(input.contentType());
        String text = plain
                ? new String(input.bytes(), StandardCharsets.UTF_8)
                : ocr.extractText(input.bytes(), input.filename());
        return RawContent.of(text);
    }

    @Override
    protected OpportunityDraft parse(RawContent raw) {
        OpportunityDraft draft = parser.parse(raw.text());
        draft.setSource(SourceKind.OCR);
        return draft;
    }
}
