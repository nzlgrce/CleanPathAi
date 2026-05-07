package com.example.cleanpathai;

public class ReportModel {

    private String id;
    private String userId;
    private String category;
    private String description;
    private String risk;
    private String location;
    private double latitude;
    private double longitude;
    private String imageUrl;
    private String status;
    private long timestamp;

    public ReportModel() {}

    // GETTERS
    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }
    public String getRisk() { return risk; }
    public String getLocation() { return location; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public String getImageUrl() { return imageUrl; }
    public String getStatus() { return status; }
    public long getTimestamp() { return timestamp; }

    // SETTERS
    public void setId(String id) { this.id = id; }
    public void setUserId(String userId) { this.userId = userId; }
    public void setCategory(String category) { this.category = category; }
    public void setDescription(String description) { this.description = description; }
    public void setRisk(String risk) { this.risk = risk; }
    public void setLocation(String location) { this.location = location; }
    public void setLatitude(double latitude) { this.latitude = latitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public void setStatus(String status) { this.status = status; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
}
