package com.rural.tourism.dto;

import com.rural.tourism.entity.ScenicSpot;

public class RecommendationItem {
    private ScenicSpot spot;
    private Double score;
    private String reason;
    private Double avgRating;

    public RecommendationItem() {}

    public RecommendationItem(ScenicSpot spot, Double score, String reason, Double avgRating) {
        this.spot = spot;
        this.score = score;
        this.reason = reason;
        this.avgRating = avgRating;
    }

    public ScenicSpot getSpot() { return spot; }
    public void setSpot(ScenicSpot spot) { this.spot = spot; }
    public Double getScore() { return score; }
    public void setScore(Double score) { this.score = score; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Double getAvgRating() { return avgRating; }
    public void setAvgRating(Double avgRating) { this.avgRating = avgRating; }
}
