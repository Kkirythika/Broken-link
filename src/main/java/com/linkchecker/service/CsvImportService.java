package com.linkchecker.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * CsvImportService
 * ------------------------------------------------
 * Reads URLs from an uploaded CSV file.
 * Supports:
 *   - Single-column CSV (just URLs)
 *   - Multi-column CSV (picks column named "url" or "link")
 *   - Skips blank lines and comment lines (#)
 *   - Trims whitespace
 *   - Handles up to 50,000+ rows efficiently
 */
@Service
public class CsvImportService {

    private static final Logger log = LoggerFactory.getLogger(CsvImportService.class);

    public List<String> parseUrls(MultipartFile file) throws Exception {
        List<String> urls = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {

            String firstLine = null;
            int urlColumnIndex = 0;
            boolean headerProcessed = false;

            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();

                // Skip blank lines and comments
                if (line.isEmpty() || line.startsWith("#")) continue;

                String[] columns = line.split(",");

                // First non-blank line: check if it's a header
                if (!headerProcessed) {
                    headerProcessed = true;
                    urlColumnIndex = detectUrlColumn(columns);
                    // If first column looks like a URL, it's not a header — include it
                    if (urlColumnIndex == -1) {
                        urlColumnIndex = 0; // default first column
                        String candidate = columns[0].trim().replaceAll("\"", "");
                        if (isValidUrl(candidate)) {
                            urls.add(candidate);
                        }
                    }
                    continue;
                }

                if (urlColumnIndex < columns.length) {
                    String url = columns[urlColumnIndex].trim().replaceAll("\"", "");
                    if (isValidUrl(url)) {
                        urls.add(url);
                    }
                }
            }
        }

        // Deduplicate while preserving order
        List<String> deduplicated = urls.stream().distinct().collect(Collectors.toList());
        log.info("CSV parsed: {} unique URLs found (from {} raw)", deduplicated.size(), urls.size());
        return deduplicated;
    }

    /**
     * Detect which column contains URLs by checking header names.
     * Returns -1 if no header found (data starts immediately).
     */
    private int detectUrlColumn(String[] headers) {
        for (int i = 0; i < headers.length; i++) {
            String h = headers[i].trim().toLowerCase().replaceAll("\"", "");
            if (h.equals("url") || h.equals("link") || h.equals("href") || h.equals("address")) {
                return i;
            }
        }
        // Check if first value looks like a URL (not a header)
        if (headers.length > 0) {
            String first = headers[0].trim().replaceAll("\"", "");
            if (isValidUrl(first)) return -1; // No header row
        }
        return 0; // Default to first column
    }

    private boolean isValidUrl(String url) {
        return url != null
                && !url.isBlank()
                && (url.startsWith("http://") || url.startsWith("https://"))
                && url.contains(".");
    }
}
