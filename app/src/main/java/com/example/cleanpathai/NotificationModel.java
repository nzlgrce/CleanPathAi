package com.example.cleanpathai;

public class NotificationModel {
    private String id;
    private String userId;
    private String title;
    private String message;
    private String type; // "report_submitted", "report_updated", etc.
    private long timestamp;
    private boolean isRead;
    private String reportId; // Link to report if applicable

    public NotificationModel() {}

    public NotificationModel(String userId, String title, String message, String type, String reportId) {
        this.userId = userId;
        this.title = title;
        this.message = message;
        this.type = type;
        this.reportId = reportId;
        this.timestamp = System.currentTimeMillis();
        this.isRead = false;
    }

    // Getters
    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public String getType() { return type; }
    public long getTimestamp() { return timestamp; }
    public boolean isRead() { return isRead; }
    public String getReportId() { return reportId; }

    // Setters
    public void setId(String id) { this.id = id; }
    public void setUserId(String userId) { this.userId = userId; }
    public void setTitle(String title) { this.title = title; }
    public void setMessage(String message) { this.message = message; }
    public void setType(String type) { this.type = type; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    public void setRead(boolean read) { isRead = read; }
    public void setReportId(String reportId) { this.reportId = reportId; }
}

