package com.linkchecker.scheduler;

import com.linkchecker.model.Link;
import com.linkchecker.repository.LinkRepository;
import com.linkchecker.service.LinkCrawlerService;
import com.linkchecker.service.LoggingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * RetryScheduler
 * ------------------------------------------------
 * Automatically re-checks TIMEOUT and BROKEN links
 * every 6 hours (configurable via cron).
 * Only retries links that have been retried < 3 times.
 */
@Component
public class RetryScheduler {

    private static final Logger log = LoggerFactory.getLogger(RetryScheduler.class);
    private static final int MAX_AUTO_RETRIES = 3;

    @Autowired private LinkRepository linkRepository;
    @Autowired private LinkCrawlerService crawlerService;
    @Autowired private LoggingService loggingService;

    /**
     * Runs every 6 hours.
     * Picks up TIMEOUT links and retries them.
     */
    @Scheduled(cron = "0 0 */6 * * *")
    public void retryTimeoutLinks() {
        List<Link> timeouts = linkRepository.findAll().stream()
                .filter(l -> l.getStatus() == Link.LinkStatus.TIMEOUT
                          && l.getRetryCount() < MAX_AUTO_RETRIES)
                .collect(Collectors.toList());

        if (timeouts.isEmpty()) {
            log.info("[Scheduler] No timeout links to retry.");
            return;
        }

        log.info("[Scheduler] Retrying {} timeout links...", timeouts.size());

        List<CompletableFuture<Link>> futures = timeouts.stream()
                .map(link -> crawlerService.checkLink(link))
                .collect(Collectors.toList());

        futures.forEach(f -> {
            try {
                Link result = f.join();
                linkRepository.save(result);
                loggingService.logLinkResult(result);
            } catch (Exception e) {
                log.error("[Scheduler] Retry failed: {}", e.getMessage());
            }
        });

        log.info("[Scheduler] Retry cycle complete.");
    }
}
