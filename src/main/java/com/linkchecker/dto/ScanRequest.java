package com.linkchecker.dto;

import java.util.List;

public class ScanRequest {

    private String name = "Unnamed Scan";
    private List<String> urls;

    public ScanRequest() {}

    public ScanRequest(String name, List<String> urls) {
        this.name = name;
        this.urls = urls;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public List<String> getUrls() { return urls; }
    public void setUrls(List<String> urls) { this.urls = urls; }
}
