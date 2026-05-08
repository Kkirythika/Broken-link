package com.linkchecker.service;

import com.linkchecker.model.Link;
import com.linkchecker.model.Replacement;
import com.linkchecker.repository.ReplacementRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.net.URL;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AutoReplacementService
 * -------------------------------------------------
 * 3-Layer replacement strategy (in priority order):
 *
 *  Layer 1 — Predefined Mapping  (confidence: 1.0)
 *    Exact old_url → new_url mappings maintained in DB or config
 *
 *  Layer 2 — Pattern-Based Fix   (confidence: 0.75)
 *    URL pattern rules: /old-blog/X → /blog/X
 *
 *  Layer 3 — Search-Based        (confidence: 0.50)
 *    Extract slug keywords from broken URL, find similar valid links
 *
 * After finding a replacement, it is saved for manual review.
 */
@Service
public class AutoReplacementService {

    private static final Logger log = LoggerFactory.getLogger(AutoReplacementService.class);

    @Autowired
    private ReplacementRepository replacementRepository;

    // ─── Layer 1: Predefined Mappings ────────────────────────────────────────
    // In production, load from DB or YAML config
    private static final Map<String, String> PREDEFINED_MAP = new HashMap<>();
    static {
        PREDEFINED_MAP.put("http://old-site.com/contact", "https://new-site.com/contact-us");
        PREDEFINED_MAP.put("http://old-site.com/about",   "https://new-site.com/about");
        PREDEFINED_MAP.put("http://old-site.com/blog",    "https://new-site.com/articles");
    }

    // ─── Layer 2: Pattern Rules ───────────────────────────────────────────────
    // Each rule: pattern → replacement template
    private static final List<PatternRule> PATTERN_RULES = new ArrayList<>();
    static {
        PATTERN_RULES.add(new PatternRule(
            Pattern.compile("^(https?://[^/]+)/old-blog/(.+)$"),
            "$1/blog/$2"
        ));
        PATTERN_RULES.add(new PatternRule(
            Pattern.compile("^(https?://[^/]+)/articles/\\d{4}/\\d{2}/(.+)$"),
            "$1/articles/$2"
        ));
        PATTERN_RULES.add(new PatternRule(
            Pattern.compile("^http://(.+)$"),
            "https://$1"    // Simple HTTP → HTTPS upgrade
        ));
    }

    /**
     * Main entry point: attempt to find a replacement for a broken link.
     * Returns Optional<Replacement> — empty if no match found.
     */
    public Optional<Replacement> findReplacement(Link brokenLink, String sessionId) {
        String brokenUrl = brokenLink.getOriginalUrl();

        // Layer 1: Check predefined mapping
        Optional<Replacement> layer1 = tryPredefinedMapping(brokenUrl, sessionId);
        if (layer1.isPresent()) {
            log.info("[Layer 1 - Predefined] {} → {}", brokenUrl, layer1.get().getNewUrl());
            return layer1;
        }

        // Layer 2: Pattern-based fix
        Optional<Replacement> layer2 = tryPatternBased(brokenUrl, sessionId);
        if (layer2.isPresent()) {
            log.info("[Layer 2 - Pattern] {} → {}", brokenUrl, layer2.get().getNewUrl());
            return layer2;
        }

        // Layer 3: Search-based (keyword extraction)
        Optional<Replacement> layer3 = trySearchBased(brokenUrl, sessionId);
        if (layer3.isPresent()) {
            log.info("[Layer 3 - Search] {} → {}", brokenUrl, layer3.get().getNewUrl());
            return layer3;
        }

        log.warn("[No Replacement Found] {}", brokenUrl);
        return Optional.empty();
    }

    // ─── Layer 1 ──────────────────────────────────────────────────────────────

    private Optional<Replacement> tryPredefinedMapping(String brokenUrl, String sessionId) {
        // Check in-memory map
        if (PREDEFINED_MAP.containsKey(brokenUrl)) {
            String newUrl = PREDEFINED_MAP.get(brokenUrl);
            Replacement r = new Replacement(brokenUrl, newUrl, 1.0,
                    Replacement.ReplacementType.PREDEFINED_MAPPING, sessionId);
            return Optional.of(replacementRepository.save(r));
        }

        // Check DB for previously saved mappings
        return replacementRepository.findByOldUrl(brokenUrl)
                .filter(r -> r.getReviewStatus() == Replacement.ReviewStatus.APPROVED);
    }

    // ─── Layer 2 ──────────────────────────────────────────────────────────────

    private Optional<Replacement> tryPatternBased(String brokenUrl, String sessionId) {
        for (PatternRule rule : PATTERN_RULES) {
            Matcher matcher = rule.pattern.matcher(brokenUrl);
            if (matcher.matches()) {
                String newUrl = matcher.replaceFirst(rule.replacement);
                // Only suggest if different from original
                if (!newUrl.equals(brokenUrl)) {
                    Replacement r = new Replacement(brokenUrl, newUrl, 0.75,
                            Replacement.ReplacementType.PATTERN_BASED, sessionId);
                    return Optional.of(replacementRepository.save(r));
                }
            }
        }
        return Optional.empty();
    }

    // ─── Layer 3 ──────────────────────────────────────────────────────────────

    private Optional<Replacement> trySearchBased(String brokenUrl, String sessionId) {
        try {
            URL url = new URL(brokenUrl);
            String path = url.getPath();

            // Extract keywords from path slug
            List<String> keywords = extractKeywords(path);
            if (keywords.isEmpty()) return Optional.empty();

            // In production: query your own search index or sitemap
            // Here we simulate by building a best-guess URL from keywords
            String baseUrl = url.getProtocol() + "://" + url.getHost();
            String suggestedSlug = String.join("-", keywords);
            String suggestedUrl = baseUrl + "/search?q=" + String.join("+", keywords);

            Replacement r = new Replacement(brokenUrl, suggestedUrl, 0.50,
                    Replacement.ReplacementType.SEARCH_BASED, sessionId);
            r.setReviewStatus(Replacement.ReviewStatus.PENDING_REVIEW); // Always needs review
            return Optional.of(replacementRepository.save(r));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private List<String> extractKeywords(String path) {
        // Remove file extensions, split on separators, filter stop words
        String cleaned = path
                .replaceAll("\\.(html|php|asp|aspx|jsp)$", "")
                .replaceAll("[^a-zA-Z0-9\\-/]", " ");

        Set<String> stopWords = new HashSet<>(Arrays.asList(
                "the", "a", "an", "of", "in", "on", "at", "to", "for", "and", "or"
        ));

        List<String> keywords = new ArrayList<>();
        for (String part : cleaned.split("[\\-/\\s]+")) {
            String word = part.toLowerCase().trim();
            if (word.length() > 2 && !stopWords.contains(word) && word.matches("[a-z0-9]+")) {
                keywords.add(word);
            }
        }
        return keywords.subList(0, Math.min(keywords.size(), 5));
    }

    // ─── Add custom mapping (admin use) ───────────────────────────────────────

    public Replacement addPredefinedMapping(String oldUrl, String newUrl, String sessionId) {
        PREDEFINED_MAP.put(oldUrl, newUrl);
        Replacement r = new Replacement(oldUrl, newUrl, 1.0,
                Replacement.ReplacementType.PREDEFINED_MAPPING, sessionId);
        r.setReviewStatus(Replacement.ReviewStatus.APPROVED);
        return replacementRepository.save(r);
    }

    // ─── Pattern Rule holder ──────────────────────────────────────────────────

    static class PatternRule {
        Pattern pattern;
        String replacement;

        PatternRule(Pattern pattern, String replacement) {
            this.pattern = pattern;
            this.replacement = replacement;
        }
    }
}
