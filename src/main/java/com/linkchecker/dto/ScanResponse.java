package com.linkchecker.dto;

public class ScanResponse {

    private String sessionId;
    private String status;
    private int totalLinks;
    private String message;

    public ScanResponse() {}

    public ScanResponse(String sessionId, String status, int totalLinks, String message) {
        this.sessionId = sessionId;
        this.status = status;
        this.totalLinks = totalLinks;
        this.message = message;
    }

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public int getTotalLinks() { return totalLinks; }
    public void setTotalLinks(int totalLinks) { this.totalLinks = totalLinks; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
