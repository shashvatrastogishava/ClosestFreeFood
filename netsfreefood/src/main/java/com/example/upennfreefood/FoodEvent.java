package com.example.upennfreefood;

/**
 * Represents a single parsed free-food event from the GroupMe CSV export.
 */
public class FoodEvent {

    private final String messageId;
    private final long createdAtUnix;
    private final String createdAtReadable;
    private final String rawText;
    private final String foodType;
    private final String locationRaw;       // original string from CSV
    private final String availabilityStatus;
    private final boolean hasImage;
    private final int favoritesCount;

    // Set after graph-matching
    private String matchedNodeId;   // ID of the CampusNode this event maps to
    private double score;           // computed ranking score (higher = better)

    public FoodEvent(String messageId, long createdAtUnix, String createdAtReadable,
                     String rawText, String foodType, String locationRaw,
                     String availabilityStatus, boolean hasImage, int favoritesCount) {
        this.messageId = messageId;
        this.createdAtUnix = createdAtUnix;
        this.createdAtReadable = createdAtReadable;
        this.rawText = rawText;
        this.foodType = foodType;
        this.locationRaw = locationRaw;
        this.availabilityStatus = availabilityStatus;
        this.hasImage = hasImage;
        this.favoritesCount = favoritesCount;
    }

    // ---- Getters ----

    public String getMessageId()          { return messageId; }
    public long   getCreatedAtUnix()      { return createdAtUnix; }
    public String getCreatedAtReadable()  { return createdAtReadable; }
    public String getRawText()            { return rawText; }
    public String getFoodType()           { return foodType; }
    public String getLocationRaw()        { return locationRaw; }
    public String getAvailabilityStatus() { return availabilityStatus; }
    public boolean hasImage()             { return hasImage; }
    public int    getFavoritesCount()     { return favoritesCount; }

    public String getMatchedNodeId()      { return matchedNodeId; }
    public void   setMatchedNodeId(String id) { this.matchedNodeId = id; }

    public double getScore()              { return score; }
    public void   setScore(double score)  { this.score = score; }

    /** True if the CSV availability_status field is "available". */
    public boolean isMarkedAvailable() {
        return "available".equalsIgnoreCase(availabilityStatus);
    }

    @Override
    public String toString() {
        return String.format("[%s] %s @ %s (score=%.2f)", createdAtReadable, foodType, locationRaw, score);
    }
}