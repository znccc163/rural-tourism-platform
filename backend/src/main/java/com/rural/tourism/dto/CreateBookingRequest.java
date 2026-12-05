package com.rural.tourism.dto;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;

public class CreateBookingRequest {
    @NotNull(message = "请选择预约时段")
    private Long scheduleId;

    @NotNull(message = "请填写预约人数")
    @Min(value = 1, message = "预约人数最少为1人")
    @Max(value = 10, message = "单次预约最多10人")
    private Integer visitorCount;

    @NotBlank(message = "请填写联系人姓名")
    private String contactName;

    @NotBlank(message = "请填写联系人手机号")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "联系人手机号格式不正确")
    private String contactPhone;

    private String remark;

    public Long getScheduleId() { return scheduleId; }
    public void setScheduleId(Long scheduleId) { this.scheduleId = scheduleId; }
    public Integer getVisitorCount() { return visitorCount; }
    public void setVisitorCount(Integer visitorCount) { this.visitorCount = visitorCount; }
    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
