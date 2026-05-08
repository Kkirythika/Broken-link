package com.linkchecker.controller;

import com.linkchecker.dto.LinkResultDto;
import com.linkchecker.dto.ScanRequest;
import com.linkchecker.dto.ScanResponse;
import com.linkchecker.model.Link;
import com.linkchecker.model.Replacement;
import com.linkchecker.model.ScanSession;
import com.linkchecker.repository.ReplacementRepository;
import com.linkchecker.service.AutoReplacementService;
import com.linkchecker.service.CsvImportService;
import com.linkchecker.service.ScanService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * REST API Endpoints:
 *  POST /api/scan-links              – JSON URL list
 *  POST /api/scan-links/csv          – CSV file upload
 *  POST /api/scan-links/builtin      – Load large_links_50000.csv
 *  GET  /api/scan-status/{id}        – Progress
 *  GET  /api/results/{id}            – Results (optional ?status=)
 *  GET  /api/results/{id}/broken     – Only broken
 *  GET  /api/sessions                – All sessions
 *  GET  /api/replacements/{id}       – Replacement suggestions
 *  POST /api/mapping                 – Add predefined mapping
 *  PUT  /api/replacements/{id}/approve
 *  PUT  /api/replacements/{id}/reject
 *  GET  /api/health
 */
@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class LinkCheckerController {

    @Autowired private ScanService scanService;
    @Autowired private AutoReplacementService replacementService;
    @Autowired private ReplacementRepository  replacementRepository;
    @Autowired private CsvImportService       csvImportService;

    // ── Scan from JSON ────────────────────────────────────────────────────────

    @PostMapping("/scan-links")
    public ResponseEntity<?> startScan(@RequestBody ScanRequest request) {
        if (request.getUrls() == null || request.getUrls().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "No URLs provided"));
        }
        String sessionId = scanService.startScan(request.getUrls());
        return ResponseEntity.ok(new ScanResponse(
                sessionId, "RUNNING", request.getUrls().size(),
                "Scan started. Poll /api/scan-status/" + sessionId
        ));
    }

    // ── Scan from CSV ─────────────────────────────────────────────────────────

    @PostMapping("/scan-links/csv")
    public ResponseEntity<?> startScanFromCsv(@RequestParam("file") MultipartFile file) {
        try {
            List<String> urls = csvImportService.parseUrls(file);
            if (urls.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "No valid URLs found in CSV"));
            }
            String sessionId = scanService.startScan(urls);
            Map<String, Object> resp = new LinkedHashMap<>();
            resp.put("sessionId",  sessionId);
            resp.put("status",     "RUNNING");
            resp.put("totalLinks", urls.size());
            resp.put("message",    "Scan started from CSV with " + urls.size() + " URLs");
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Failed to parse CSV: " + e.getMessage()));
        }
    }

    // ── Scan from built-in 50k dataset ────────────────────────────────────────

    @PostMapping("/scan-links/builtin")
    public ResponseEntity<?> startBuiltinScan() {
        try {
            String sessionId = scanService.startBuiltinDatasetScan();
            Map<String, Object> resp = new LinkedHashMap<>();
            resp.put("sessionId", sessionId);
            resp.put("status",    "RUNNING");
            resp.put("totalLinks", 49999);
            resp.put("message",   "50,000 link dataset scan started");
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", e.getMessage()));
        }
    }

    // ── Status ────────────────────────────────────────────────────────────────

    @GetMapping("/scan-status/{sessionId}")
    public ResponseEntity<?> getScanStatus(@PathVariable String sessionId) {
        Optional<ScanSession> session = scanService.getSessionStatus(sessionId);
        if (session.isEmpty()) return ResponseEntity.notFound().build();
        ScanSession s = session.get();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("sessionId",       s.getSessionId());
        result.put("status",          s.getSessionStatus());
        result.put("totalLinks",      s.getTotalLinks());
        result.put("processedLinks",  s.getProcessedLinks());
        result.put("progressPercent", s.getProgressPercent());
        result.put("validCount",      s.getValidCount());
        result.put("brokenCount",     s.getBrokenCount());
        result.put("redirectedCount", s.getRedirectedCount());
        result.put("timeoutCount",    s.getTimeoutCount());
        result.put("startedAt",       s.getStartedAt() != null ? s.getStartedAt().toString() : "");
        result.put("completedAt",     s.getCompletedAt() != null ? s.getCompletedAt().toString() : "");
        return ResponseEntity.ok(result);
    }

    // ── Results ───────────────────────────────────────────────────────────────

    @GetMapping("/results/{sessionId}")
    public ResponseEntity<List<LinkResultDto>> getResults(
            @PathVariable String sessionId,
            @RequestParam(required = false) String status) {
        List<Link> links = scanService.getResults(sessionId, status);
        List<LinkResultDto> dtos = links.stream().map(LinkResultDto::fromLink).collect(Collectors.toList());
        return ResponseEntity.ok(dtos);
    }

    @GetMapping("/results/{sessionId}/broken")
    public ResponseEntity<List<LinkResultDto>> getBrokenLinks(@PathVariable String sessionId) {
        List<Link> links = scanService.getResults(sessionId, "BROKEN");
        List<LinkResultDto> dtos = links.stream().map(l -> {
            LinkResultDto dto = LinkResultDto.fromLink(l);
            boolean reviewed = replacementRepository.findByOldUrl(l.getOriginalUrl())
                    .map(Replacement::isManuallyReviewed).orElse(false);
            dto.setManuallyReviewed(reviewed);
            return dto;
        }).collect(Collectors.toList());
        return ResponseEntity.ok(dtos);
    }

    // ── Sessions ──────────────────────────────────────────────────────────────

    @GetMapping("/sessions")
    public ResponseEntity<List<ScanSession>> getAllSessions() {
        return ResponseEntity.ok(scanService.getAllSessions());
    }

    // ── Replacements ──────────────────────────────────────────────────────────

    @GetMapping("/replacements/{sessionId}")
    public ResponseEntity<List<Replacement>> getReplacements(@PathVariable String sessionId) {
        return ResponseEntity.ok(replacementRepository.findByScanSessionId(sessionId));
    }

    @PostMapping("/mapping")
    public ResponseEntity<?> addMapping(@RequestBody Map<String, String> body) {
        String oldUrl = body.get("oldUrl");
        String newUrl = body.get("newUrl");
        if (oldUrl == null || newUrl == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Both oldUrl and newUrl required"));
        }
        Replacement r = replacementService.addPredefinedMapping(oldUrl, newUrl, "manual");
        return ResponseEntity.ok(r);
    }

    @PutMapping("/replacements/{id}/approve")
    public ResponseEntity<?> approve(@PathVariable Long id) {
        return replacementRepository.findById(id).map(r -> {
            r.setReviewStatus(Replacement.ReviewStatus.APPROVED);
            r.setManuallyReviewed(true);
            return ResponseEntity.ok(replacementRepository.save(r));
        }).orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/replacements/{id}/reject")
    public ResponseEntity<?> reject(@PathVariable Long id) {
        return replacementRepository.findById(id).map(r -> {
            r.setReviewStatus(Replacement.ReviewStatus.REJECTED);
            r.setManuallyReviewed(true);
            return ResponseEntity.ok(replacementRepository.save(r));
        }).orElse(ResponseEntity.notFound().build());
    }

    // ── Health ────────────────────────────────────────────────────────────────

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "service", "Broken Link Detection System"));
    }
}
