package com.linkchecker.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "replacements")
public class Replacement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "old_url", nullable = false, length = 2048)
    private String oldUrl;

    @Column(name = "new_url", length = 2048)
    private String newUrl;

    @Column(name = "confidence_score")
    private Double confidenceScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "replacement_type")
    private ReplacementType replacementType;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status")
    private ReviewStatus reviewStatus;

    @Column(name = "manually_reviewed")
    private boolean manuallyReviewed = false;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "scan_session_id")
    private String scanSessionId;

    public enum ReplacementType {
        PREDEFINED_MAPPING, PATTERN_BASED, SEARCH_BASED, MANUAL
    }

    public enum ReviewStatus {
        PENDING_REVIEW, APPROVED, REJECTED
    }

    public Replacement() {}

    public Replacement(String oldUrl, String newUrl, Double confidenceScore,
                       ReplacementType type, String scanSessionId) {
        this.oldUrl = oldUrl;
        this.newUrl = newUrl;
        this.confidenceScore = confidenceScore;
        this.replacementType = type;
        this.reviewStatus = ReviewStatus.PENDING_REVIEW;
        this.manuallyReviewed = false;
        this.scanSessionId = scanSessionId;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getOldUrl() { return oldUrl; }
    public void setOldUrl(String oldUrl) { this.oldUrl = oldUrl; }

    public String getNewUrl() { return newUrl; }
    public void setNewUrl(String newUrl) { this.newUrl = newUrl; }

    public Double getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(Double confidenceScore) { this.confidenceScore = confidenceScore; }

    public ReplacementType getReplacementType() { return replacementType; }
    public void setReplacementType(ReplacementType replacementType) { this.replacementType = replacementType; }

    public ReviewStatus getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(ReviewStatus reviewStatus) { this.reviewStatus = reviewStatus; }

    public boolean isManuallyReviewed() { return manuallyReviewed; }
    public void setManuallyReviewed(boolean manuallyReviewed) { this.manuallyReviewed = manuallyReviewed; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public String getScanSessionId() { return scanSessionId; }
    public void setScanSessionId(String scanSessionId) { this.scanSessionId = scanSessionId; }
}
