package com.sujog.adapter.ocr;

import com.sujog.config.AppProperties;
import com.sujog.web.error.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

@Component
public class TesseractCliAdapter implements OcrEngine {

    private static final Logger log = LoggerFactory.getLogger(TesseractCliAdapter.class);
    private static final Set<String> SUPPORTED = Set.of("png", "jpg", "jpeg", "tif", "tiff", "bmp", "gif", "webp");

    private final AppProperties.Ocr config;

    public TesseractCliAdapter(AppProperties props) {
        this.config = props.ocr();
    }

    @Override
    public String extractText(byte[] image, String filename) {
        String ext = extension(filename);
        if (!SUPPORTED.contains(ext)) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Upload the notice as a PNG, JPG, TIFF or WebP image");
        }
        Path dir = null;
        try {
            dir = Files.createTempDirectory("sujog-ocr");
            Path input = dir.resolve("notice." + ext);
            Files.write(input, image);

            Process process = new ProcessBuilder(
                    config.tesseractPath(), input.toString(), "stdout", "-l", config.languages(), "--psm", "3")
                    .start();

            CompletableFuture<String> out = read(process.getInputStream());
            CompletableFuture<String> err = read(process.getErrorStream());

            if (!process.waitFor(config.timeoutSeconds(), TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new OcrUnavailableException("Reading the image took too long. Try a smaller or clearer file.");
            }
            if (process.exitValue() != 0) {
                log.warn("tesseract exited with {}: {}", process.exitValue(), err.join());
                throw new OcrUnavailableException("The image could not be read. Try a clearer photo or scan.");
            }
            return out.join();
        } catch (IOException e) {
            log.error("Could not start tesseract at '{}'", config.tesseractPath(), e);
            throw new OcrUnavailableException(
                    "Text recognition is not set up on this server. You can still type the details in by hand.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new OcrUnavailableException("Reading the image was interrupted", e);
        } finally {
            deleteQuietly(dir);
        }
    }

    private static CompletableFuture<String> read(InputStream stream) {
        return CompletableFuture.supplyAsync(() -> {
            try (stream) {
                return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                return "";
            }
        });
    }

    private static String extension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    private static void deleteQuietly(Path dir) {
        if (dir == null) {
            return;
        }
        try (Stream<Path> files = Files.walk(dir)) {
            files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
        }
    }
}
