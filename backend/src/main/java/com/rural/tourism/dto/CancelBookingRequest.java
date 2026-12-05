package com.rural.tourism.dto;

import javax.validation.constraints.Size;

public class CancelBookingRequest {

    @Size(max = 200, message = "取消原因不能超过200字")
    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
