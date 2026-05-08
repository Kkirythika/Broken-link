package com.linkchecker.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "scan_sessions")
public class ScanSession {

    @Id
    @Column(name = "session_id")
    private String sessionId;

    @Column(name = "total_links")
    private int totalLinks;

    @Column(name = "processed_links")
    private int processedLinks;

    @Column(name = "valid_count")
    private int validCount;

    @Column(name = "broken_count")
    private int brokenCount;

    @Column(name = "redirected_count")
    private int redirectedCount;

    @Column(name = "timeout_count")
    private int timeoutCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "session_status")
    private SessionStatus sessionStatus;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    public enum SessionStatus {
        QUEUED, RUNNING, COMPLETED, FAILED, PAUSED
    }

    public ScanSession() {}

    public ScanSession(String sessionId) {
        this.sessionId = sessionId;
        this.sessionStatus = SessionStatus.QUEUED;
        this.startedAt = LocalDateTime.now();
    }

    // Getters & Setters
    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public int getTotalLinks() { return totalLinks; }
    public void setTotalLinks(int totalLinks) { this.totalLinks = totalLinks; }

    public int getProcessedLinks() { return processedLinks; }
    public void setProcessedLinks(int processedLinks) { this.processedLinks = processedLinks; }

    public int getValidCount() { return validCount; }
    public void setValidCount(int validCount) { this.validCount = validCount; }

    public int getBrokenCount() { return brokenCount; }
    public void setBrokenCount(int brokenCount) { this.brokenCount = brokenCount; }

    public int getRedirectedCount() { return redirectedCount; }
    public void setRedirectedCount(int redirectedCount) { this.redirectedCount = redirectedCount; }

    public int getTimeoutCount() { return timeoutCount; }
    public void setTimeoutCount(int timeoutCount) { this.timeoutCount = timeoutCount; }

    public SessionStatus getSessionStatus() { return sessionStatus; }
    public void setSessionStatus(SessionStatus sessionStatus) { this.sessionStatus = sessionStatus; }

    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }

    public int getProgressPercent() {
        if (totalLinks == 0) return 0;
        return (int) ((processedLinks * 100.0) / totalLinks);
    }
}
