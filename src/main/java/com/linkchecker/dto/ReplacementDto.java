package com.linkchecker.dto;

public class ReplacementDto {

    private String oldUrl;
    private String newUrl;

    public ReplacementDto() {}

    public ReplacementDto(String oldUrl, String newUrl) {
        this.oldUrl = oldUrl;
        this.newUrl = newUrl;
    }

    public String getOldUrl() { return oldUrl; }
    public void setOldUrl(String oldUrl) { this.oldUrl = oldUrl; }

    public String getNewUrl() { return newUrl; }
    public void setNewUrl(String newUrl) { this.newUrl = newUrl; }
}
