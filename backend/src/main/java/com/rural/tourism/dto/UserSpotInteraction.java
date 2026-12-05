package com.rural.tourism.dto;

/**
 * 推荐算法轻量交互投影（避免全表加载订单/评价大字段造成内存浪费与 OOM）
 */
public class UserSpotInteraction {
    private Long userId;
    private Long spotId;
    private Long cnt;
    private Integer rating;

    public UserSpotInteraction() {}

    public UserSpotInteraction(Long userId, Long spotId, Long cnt, Integer rating) {
        this.userId = userId;
        this.spotId = spotId;
        this.cnt = cnt;
        this.rating = rating;
    }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getSpotId() { return spotId; }
    public void setSpotId(Long spotId) { this.spotId = spotId; }
    public Long getCnt() { return cnt; }
    public void setCnt(Long cnt) { this.cnt = cnt; }
    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }
}
