package com.rural.tourism.dto;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

public class BatchScheduleRequest {
    @NotNull(message = "景点ID不能为空")
    private Long spotId;

    @NotBlank(message = "开始日期不能为空，格式 yyyy-MM-dd")
    private String startDate;

    @NotNull(message = "生成天数不能为空")
    @Min(value = 1, message = "至少生成1天")
    @Max(value = 30, message = "单次最多生成30天")
    private Integer days;

    @NotBlank(message = "时段描述不能为空")
    private String timeSlot;

    @NotNull(message = "接待上限不能为空")
    @Min(value = 1, message = "名额上限至少为1")
    private Integer totalCount;

    public Long getSpotId() { return spotId; }
    public void setSpotId(Long spotId) { this.spotId = spotId; }
    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate; }
    public Integer getDays() { return days; }
    public void setDays(Integer days) { this.days = days; }
    public String getTimeSlot() { return timeSlot; }
    public void setTimeSlot(String timeSlot) { this.timeSlot = timeSlot; }
    public Integer getTotalCount() { return totalCount; }
    public void setTotalCount(Integer totalCount) { this.totalCount = totalCount; }
}
