package com.linkchecker.service;

import com.linkchecker.model.Link;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.*;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * LinkCrawlerService
 * -------------------------------------------------
 * Checks each URL using:
 *   1. HEAD request (fast, minimal data)
 *   2. Fallback to GET if HEAD returns 405 or fails
 *   3. Follows redirects up to 5 hops (loop detection)
 *   4. Retry logic: max 2 retries with backoff
 *   5. Timeout: 10 seconds per request
 */
@Service
public class LinkCrawlerService {

    private static final Logger log = LoggerFactory.getLogger(LinkCrawlerService.class);

    private static final int TIMEOUT_SECONDS = 10;
    private static final int MAX_RETRIES = 2;
    private static final int MAX_REDIRECTS = 5;
    private static final long RETRY_DELAY_MS = 1000;

    // Domain-level rate limiting: track last request time per domain
    private final java.util.concurrent.ConcurrentHashMap<String, Long> domainLastRequestTime
            = new java.util.concurrent.ConcurrentHashMap<>();

    private final HttpClient httpClient;

    public LinkCrawlerService() {
        this.httpClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)  // We handle redirects manually
                .connectTimeout(Duration.ofSeconds(TIMEOUT_SECONDS))
                .build();
    }

    /**
     * Async check a single link.
     * Returns a populated Link object with status, code, response time.
     */
    @Async("linkCheckerExecutor")
    public CompletableFuture<Link> checkLink(Link link) {
        String url = link.getOriginalUrl();

        // Validate URL format first
        if (!isValidUrl(url)) {
            link.setStatus(Link.LinkStatus.BROKEN);
            link.setErrorMessage("Invalid URL format");
            return CompletableFuture.completedFuture(link);
        }

        // Apply per-domain rate limit: min 200ms between requests to same domain
        applyRateLimit(url);

        Instant start = Instant.now();
        CheckResult result = checkWithRetry(url, 0);
        long responseTime = Duration.between(start, Instant.now()).toMillis();

        link.setResponseTimeMs(responseTime);
        link.setHttpStatusCode(result.statusCode);
        link.setFinalUrl(result.finalUrl);
        link.setErrorMessage(result.errorMessage);
        link.setStatus(result.linkStatus);
        link.setRetryCount(result.retryCount);
        link.setCheckedAt(java.time.LocalDateTime.now());

        log.info("Checked [{}] → {} ({} ms)", url, result.linkStatus, responseTime);
        return CompletableFuture.completedFuture(link);
    }

    // ─── Internal retry wrapper ──────────────────────────────────────────────

    private CheckResult checkWithRetry(String url, int attempt) {
        try {
            CheckResult result = performCheck(url);
            result.retryCount = attempt;
            return result;
        } catch (Exception e) {
            if (attempt < MAX_RETRIES) {
                log.warn("Retry {} for URL: {} — Reason: {}", attempt + 1, url, e.getMessage());
                sleep(RETRY_DELAY_MS * (attempt + 1));
                return checkWithRetry(url, attempt + 1);
            }
            CheckResult failed = new CheckResult();
            failed.linkStatus = Link.LinkStatus.BROKEN;
            failed.errorMessage = "Failed after " + MAX_RETRIES + " retries: " + e.getMessage();
            failed.retryCount = attempt;
            failed.finalUrl = url;
            return failed;
        }
    }

    // ─── Core HTTP check logic ───────────────────────────────────────────────

    private CheckResult performCheck(String url) throws IOException, InterruptedException {
        // Step 1: Try HEAD request
        CheckResult result = sendRequest(url, "HEAD", new HashSet<>(), 0);

        // Step 2: Fallback to GET if HEAD not allowed (405 Method Not Allowed)
        if (result.statusCode != null && result.statusCode == 405) {
            log.debug("HEAD not allowed for {}, falling back to GET", url);
            result = sendRequest(url, "GET", new HashSet<>(), 0);
        }

        return result;
    }

    private CheckResult sendRequest(String url, String method,
                                     Set<String> visitedUrls, int redirectDepth) 
                                     throws IOException, InterruptedException {

        CheckResult result = new CheckResult();
        result.finalUrl = url;

        // Detect redirect loops
        if (redirectDepth > MAX_REDIRECTS) {
            result.linkStatus = Link.LinkStatus.BROKEN;
            result.errorMessage = "Infinite redirect loop detected (>" + MAX_REDIRECTS + " hops)";
            return result;
        }
        if (visitedUrls.contains(url)) {
            result.linkStatus = Link.LinkStatus.BROKEN;
            result.errorMessage = "Redirect cycle detected";
            return result;
        }
        visitedUrls.add(url);

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .method(method, HttpRequest.BodyPublishers.noBody())
                    .timeout(Duration.ofSeconds(TIMEOUT_SECONDS))
                    .header("User-Agent", "LinkChecker/1.0 (Broken Link Detection System)")
                    .header("Accept", "*/*")
                    .build();

            HttpResponse<Void> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.discarding());

            int statusCode = response.statusCode();
            result.statusCode = statusCode;

            // Handle redirects manually
            if (statusCode == 301 || statusCode == 302 || statusCode == 307 || statusCode == 308) {
                String location = response.headers().firstValue("Location").orElse(null);
                if (location != null) {
                    // Handle relative redirects
                    String absoluteLocation = resolveUrl(url, location);
                    applyRateLimit(absoluteLocation);
                    CheckResult redirectResult = sendRequest(absoluteLocation, method,
                            visitedUrls, redirectDepth + 1);
                    redirectResult.statusCode = statusCode; // Keep original status
                    redirectResult.finalUrl = absoluteLocation;
                    redirectResult.linkStatus = Link.LinkStatus.REDIRECTED;
                    return redirectResult;
                }
            }

            // Determine status
            if (statusCode >= 200 && statusCode < 300) {
                result.linkStatus = Link.LinkStatus.VALID;
            } else if (statusCode >= 400) {
                result.linkStatus = Link.LinkStatus.BROKEN;
                result.errorMessage = "HTTP Error: " + statusCode;
            } else {
                result.linkStatus = Link.LinkStatus.BROKEN;
                result.errorMessage = "Unexpected status: " + statusCode;
            }

        } catch (java.net.http.HttpTimeoutException e) {
            result.linkStatus = Link.LinkStatus.TIMEOUT;
            result.errorMessage = "Request timed out after " + TIMEOUT_SECONDS + "s";
        } catch (UnknownHostException e) {
            result.linkStatus = Link.LinkStatus.DNS_FAILURE;
            result.errorMessage = "DNS resolution failed: " + e.getMessage();
        } catch (ConnectException e) {
            result.linkStatus = Link.LinkStatus.BROKEN;
            result.errorMessage = "Connection refused: " + e.getMessage();
        } catch (IllegalArgumentException e) {
            result.linkStatus = Link.LinkStatus.BROKEN;
            result.errorMessage = "Invalid URL syntax: " + e.getMessage();
        }

        return result;
    }

    // ─── Utility Methods ─────────────────────────────────────────────────────

    private void applyRateLimit(String url) {
        try {
            String domain = new URL(url).getHost();
            long now = System.currentTimeMillis();
            Long lastRequest = domainLastRequestTime.get(domain);
            if (lastRequest != null) {
                long elapsed = now - lastRequest;
                if (elapsed < 200) {
                    sleep(200 - elapsed);
                }
            }
            domainLastRequestTime.put(domain, System.currentTimeMillis());
        } catch (Exception ignored) {}
    }

    private String resolveUrl(String base, String location) {
        try {
            if (location.startsWith("http://") || location.startsWith("https://")) {
                return location;
            }
            URL baseUrl = new URL(base);
            return new URL(baseUrl, location).toString();
        } catch (Exception e) {
            return location;
        }
    }

    private boolean isValidUrl(String url) {
        try {
            new URL(url).toURI();
            return url.startsWith("http://") || url.startsWith("https://");
        } catch (Exception e) {
            return false;
        }
    }

    private void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    // ─── Internal result holder ───────────────────────────────────────────────

    static class CheckResult {
        Link.LinkStatus linkStatus;
        Integer statusCode;
        String finalUrl;
        String errorMessage;
        int retryCount;
    }
}