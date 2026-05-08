package com.linkchecker.service;

import com.linkchecker.model.Link;
import com.linkchecker.model.Replacement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * LoggingService
 * -------------------------------------------------
 * Structured logging for:
 *  - All broken link results
 *  - All replacement suggestions
 *  - Stored in /logs/broken_links.log and /logs/replacements.log
 */
@Service
public class LoggingService {

    private static final Logger log = LoggerFactory.getLogger(LoggingService.class);
    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public void logLinkResult(Link link) {
        String status = link.getStatus() != null ? link.getStatus().name() : "UNKNOWN";

        if (link.getStatus() == Link.LinkStatus.BROKEN
                || link.getStatus() == Link.LinkStatus.DNS_FAILURE
                || link.getStatus() == Link.LinkStatus.TIMEOUT) {
            log.warn("[BROKEN] URL={} | Status={} | HTTP={} | Error={} | ResponseTime={}ms",
                    link.getOriginalUrl(), status,
                    link.getHttpStatusCode(), link.getErrorMessage(), link.getResponseTimeMs());
            writeToFile("logs/broken_links.log",
                    String.format("[%s] BROKEN | %s | HTTP:%s | %s",
                            LocalDateTime.now().format(DTF), link.getOriginalUrl(),
                            link.getHttpStatusCode(), link.getErrorMessage()));
        } else {
            log.info("[{}] URL={} | HTTP={} | FinalURL={} | ResponseTime={}ms",
                    status, link.getOriginalUrl(), link.getHttpStatusCode(),
                    link.getFinalUrl(), link.getResponseTimeMs());
        }
    }

    public void logReplacement(String oldUrl, Replacement replacement) {
        log.info("[REPLACEMENT] {} → {} | Type={} | Confidence={}",
                oldUrl, replacement.getNewUrl(),
                replacement.getReplacementType(), replacement.getConfidenceScore());

        writeToFile("logs/replacements.log",
                String.format("[%s] %s → %s | Type=%s | Confidence=%.2f | Review=%s",
                        LocalDateTime.now().format(DTF),
                        oldUrl, replacement.getNewUrl(),
                        replacement.getReplacementType(), replacement.getConfidenceScore(),
                        replacement.getReviewStatus()));
    }

    private void writeToFile(String path, String message) {
        try {
            java.io.File file = new java.io.File(path);
            file.getParentFile().mkdirs();
            try (PrintWriter pw = new PrintWriter(new FileWriter(file, true))) {
                pw.println(message);
            }
        } catch (IOException e) {
            log.error("Failed to write log: {}", e.getMessage());
        }
    }
}
