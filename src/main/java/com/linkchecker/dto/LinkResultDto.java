package com.linkchecker.dto;

import com.linkchecker.model.Link;

import java.time.LocalDateTime;

public class LinkResultDto {

    private Long id;
    private String originalUrl;
    private String status;
    private Integer httpStatusCode;
    private String finalUrl;
    private String errorMessage;
    private Long responseTimeMs;
    private int retryCount;
    private LocalDateTime checkedAt;
    private String scanSessionId;
    private boolean manuallyReviewed;

    public LinkResultDto() {}

    public static LinkResultDto fromLink(Link link) {
        LinkResultDto dto = new LinkResultDto();
        dto.setId(link.getId());
        dto.setOriginalUrl(link.getOriginalUrl());
        dto.setStatus(link.getStatus() != null ? link.getStatus().name() : null);
        dto.setHttpStatusCode(link.getHttpStatusCode());
        dto.setFinalUrl(link.getFinalUrl());
        dto.setErrorMessage(link.getErrorMessage());
        dto.setResponseTimeMs(link.getResponseTimeMs());
        dto.setRetryCount(link.getRetryCount());
        dto.setCheckedAt(link.getCheckedAt());
        dto.setScanSessionId(link.getScanSessionId());
        dto.setManuallyReviewed(false);
        return dto;
    }

    // Getters & Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getOriginalUrl() { return originalUrl; }
    public void setOriginalUrl(String originalUrl) { this.originalUrl = originalUrl; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getHttpStatusCode() { return httpStatusCode; }
    public void setHttpStatusCode(Integer httpStatusCode) { this.httpStatusCode = httpStatusCode; }

    public String getFinalUrl() { return finalUrl; }
    public void setFinalUrl(String finalUrl) { this.finalUrl = finalUrl; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public Long getResponseTimeMs() { return responseTimeMs; }
    public void setResponseTimeMs(Long responseTimeMs) { this.responseTimeMs = responseTimeMs; }

    public int getRetryCount() { return retryCount; }
    public void setRetryCount(int retryCount) { this.retryCount = retryCount; }

    public LocalDateTime getCheckedAt() { return checkedAt; }
    public void setCheckedAt(LocalDateTime checkedAt) { this.checkedAt = checkedAt; }

    public String getScanSessionId() { return scanSessionId; }
    public void setScanSessionId(String scanSessionId) { this.scanSessionId = scanSessionId; }

    public boolean isManuallyReviewed() { return manuallyReviewed; }
    public void setManuallyReviewed(boolean manuallyReviewed) { this.manuallyReviewed = manuallyReviewed; }
}
