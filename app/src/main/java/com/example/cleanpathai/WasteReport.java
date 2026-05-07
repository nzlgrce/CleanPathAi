package com.example.cleanpathai;

public class WasteReport {

    String imagePath;
    String category;
    String description;
    String risk;
    String location;

    public WasteReport(String imagePath, String category, String description, String risk, String location) {
        this.imagePath = imagePath;
        this.category = category;
        this.description = description;
        this.risk = risk;
        this.location = location;
    }

    public String getImagePath() {
        return imagePath;
    }

    public String getCategory() {
        return category;
    }

    public String getDescription() {
        return description;
    }

    public String getRisk() {
        return risk;
    }

    public String getLocation() {
        return location;
    }
}
