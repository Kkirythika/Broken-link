package com.linkchecker.service;

import com.linkchecker.model.Link;
import com.linkchecker.model.Replacement;
import com.linkchecker.model.ScanSession;
import com.linkchecker.repository.LinkRepository;
import com.linkchecker.repository.ScanSessionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Service
public class ScanService {

    private static final Logger log = LoggerFactory.getLogger(ScanService.class);
    private static final int BATCH_SIZE = 200;

    @Autowired private LinkCrawlerService     crawlerService;
    @Autowired private AutoReplacementService replacementService;
    @Autowired private LinkRepository         linkRepository;
    @Autowired private ScanSessionRepository  sessionRepository;
    @Autowired private LoggingService         loggingService;

    // ── Start scan from URL list ─────────────────────────────────────────────

    public String startScan(List<String> urls) {
        String sessionId = UUID.randomUUID().toString();
        List<String> distinct = urls.stream().distinct().collect(Collectors.toList());

        ScanSession session = new ScanSession(sessionId);
        session.setTotalLinks(distinct.size());
        session.setSessionStatus(ScanSession.SessionStatus.RUNNING);
        sessionRepository.save(session);

        log.info("Session {} created — {} unique URLs", sessionId, distinct.size());

        List<Link> links = distinct.stream()
                .map(url -> new Link(url, sessionId))
                .collect(Collectors.toList());
        linkRepository.saveAll(links);

        processScanAsync(links, session);
        return sessionId;
    }

    // ── Start scan from built-in 50k dataset ───────────────────────────────

    public String startBuiltinDatasetScan() throws Exception {
        List<String> urls = new ArrayList<>();
        ClassPathResource res = new ClassPathResource("large_links_50000.csv");

        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(res.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            boolean first = true;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                if (first) {
                    first = false;
                    if (line.toLowerCase().startsWith("url")) continue;
                }
                if (line.startsWith("http")) urls.add(line);
            }
        }

        log.info("Built-in dataset loaded: {} URLs", urls.size());
        return startScan(urls);
    }

    // ── Async batch processor ────────────────────────────────────────────────

    @Async("linkCheckerExecutor")
    public void processScanAsync(List<Link> links, ScanSession session) {
        log.info("Processing {} links in batches of {}", links.size(), BATCH_SIZE);
        List<List<Link>> batches = partition(links, BATCH_SIZE);
        int processed = 0;

        for (List<Link> batch : batches) {

            // Fire all checks in parallel
            List<CompletableFuture<Link>> futures = batch.stream()
                    .map(link -> crawlerService.checkLink(link))
                    .collect(Collectors.toList());

            // Collect results
            List<Link> results = futures.stream()
                    .map(f -> {
                        try { return f.join(); }
                        catch (Exception e) {
                            log.error("Future failed: {}", e.getMessage());
                            return null;
                        }
                    })
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());

            // Save each result & trigger replacement
            for (Link result : results) {
                linkRepository.save(result);
                loggingService.logLinkResult(result);
                if (result.getStatus() == Link.LinkStatus.BROKEN
                        || result.getStatus() == Link.LinkStatus.DNS_FAILURE) {
                    Optional<Replacement> rep =
                            replacementService.findReplacement(result, session.getSessionId());
                    rep.ifPresent(r -> loggingService.logReplacement(result.getOriginalUrl(), r));
                }
            }

            processed += results.size();

            // ── FIX: count directly from DB — 100% accurate ───────────────
            updateProgressFromDb(session.getSessionId(), processed);

            log.info("Session {}: {}/{} processed", session.getSessionId(), processed, session.getTotalLinks());
        }

        // Final update from DB
        updateProgressFromDb(session.getSessionId(), processed);

        sessionRepository.findById(session.getSessionId()).ifPresent(s -> {
            s.setSessionStatus(ScanSession.SessionStatus.COMPLETED);
            s.setCompletedAt(LocalDateTime.now());
            sessionRepository.save(s);
        });

        log.info("Scan {} COMPLETED", session.getSessionId());
    }

    // ── Count directly from DB — fixes valid=0 bug ───────────────────────────

    @Transactional
    private void updateProgressFromDb(String sessionId, int processed) {
        sessionRepository.findById(sessionId).ifPresent(s -> {
            s.setProcessedLinks(processed);

            // Count each status directly from DB — always accurate
            long valid      = linkRepository.countByScanSessionIdAndStatus(sessionId, Link.LinkStatus.VALID);
            long broken     = linkRepository.countByScanSessionIdAndStatus(sessionId, Link.LinkStatus.BROKEN)
                            + linkRepository.countByScanSessionIdAndStatus(sessionId, Link.LinkStatus.DNS_FAILURE);
            long redirected = linkRepository.countByScanSessionIdAndStatus(sessionId, Link.LinkStatus.REDIRECTED);
            long timeout    = linkRepository.countByScanSessionIdAndStatus(sessionId, Link.LinkStatus.TIMEOUT);

            s.setValidCount((int) valid);
            s.setBrokenCount((int) broken);
            s.setRedirectedCount((int) redirected);
            s.setTimeoutCount((int) timeout);

            sessionRepository.save(s);

            log.debug("Progress update — valid={} broken={} redirected={} timeout={}",
                    valid, broken, redirected, timeout);
        });
    }

    // ── Queries ───────────────────────────────────────────────────────────────

    public Optional<ScanSession> getSessionStatus(String sessionId) {
        return sessionRepository.findById(sessionId);
    }

    public List<Link> getResults(String sessionId, String statusFilter) {
        if (statusFilter != null && !statusFilter.isBlank()) {
            try {
                Link.LinkStatus status = Link.LinkStatus.valueOf(statusFilter.toUpperCase());
                return linkRepository.findByScanSessionIdAndStatus(sessionId, status);
            } catch (IllegalArgumentException e) {
                return linkRepository.findByScanSessionId(sessionId);
            }
        }
        return linkRepository.findByScanSessionId(sessionId);
    }

    public List<ScanSession> getAllSessions() {
        return sessionRepository.findAllByOrderByStartedAtDesc();
    }

    // ── Partition ──────────────────────────────────────────────────────────────

    private <T> List<List<T>> partition(List<T> list, int size) {
        List<List<T>> parts = new ArrayList<>();
        for (int i = 0; i < list.size(); i += size) {
            parts.add(list.subList(i, Math.min(i + size, list.size())));
        }
        return parts;
    }
}