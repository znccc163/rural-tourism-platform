package com.rural.tourism.dto;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public class VerifyBookingRequest {

    @NotBlank(message = "请输入核销码")
    @Size(max = 16, message = "核销码长度不正确")
    private String verifyCode;

    public String getVerifyCode() { return verifyCode; }
    public void setVerifyCode(String verifyCode) { this.verifyCode = verifyCode; }
}
