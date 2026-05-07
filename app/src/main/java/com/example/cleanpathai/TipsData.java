package com.example.cleanpathai;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Data class for storing daily waste management tips
 */
public class TipsData {
    
    private static final List<Tip> tips = new ArrayList<>();
    private static final Random random = new Random();
    
    static {
        // Initialize tips - matching Barangay Tips from the app
        tips.add(new Tip(
            "Segregate Properly",
            "Sort biodegradable, recyclable, and residual waste to keep your barangay clean."
        ));
        
        tips.add(new Tip(
            "Avoid Burning Trash",
            "Burning garbage releases dangerous toxins harmful to health and the environment."
        ));
        
        tips.add(new Tip(
            "Follow Collection Schedules",
            "Dispose waste only during collection times to avoid pests and foul odor."
        ));
        
        tips.add(new Tip(
            "Minimize Plastic Usage",
            "Use eco-bags, reusable containers, and refillable bottles to reduce plastic waste."
        ));
        
        tips.add(new Tip(
            "Report Illegal Dumping",
            "Report improper waste disposal immediately to barangay officials."
        ));
        
        tips.add(new Tip(
            "Compost Organic Waste",
            "Turn kitchen scraps and garden waste into nutrient-rich compost for your plants."
        ));
        
        tips.add(new Tip(
            "Keep Waste Bins Covered",
            "Always cover your waste bins to prevent pests, odors, and contamination."
        ));
        
        tips.add(new Tip(
            "Recycle Electronics Properly",
            "Don't throw away old electronics. Bring them to designated recycling centers."
        ));
        
        tips.add(new Tip(
            "Use Reusable Water Bottles",
            "Carry a reusable water bottle instead of buying single-use plastic bottles."
        ));
        
        tips.add(new Tip(
            "Participate in Community Cleanups",
            "Join local clean-up events in your area. Community efforts make a big difference in keeping neighborhoods clean."
        ));
    }
    
    /**
     * Get a random tip
     */
    public static Tip getRandomTip() {
        if (tips.isEmpty()) {
            return new Tip("Stay Clean", "Keep your environment clean and green!");
        }
        return tips.get(random.nextInt(tips.size()));
    }
    
    /**
     * Get tip by index (for daily rotation)
     */
    public static Tip getTipByIndex(int index) {
        if (tips.isEmpty()) {
            return new Tip("Stay Clean", "Keep your environment clean and green!");
        }
        return tips.get(index % tips.size());
    }
    
    /**
     * Get total number of tips
     */
    public static int getTipCount() {
        return tips.size();
    }
    
    /**
     * Tip model class
     */
    public static class Tip {
        private String title;
        private String message;
        
        public Tip(String title, String message) {
            this.title = title;
            this.message = message;
        }
        
        public String getTitle() {
            return title;
        }
        
        public String getMessage() {
            return message;
        }
    }
}








