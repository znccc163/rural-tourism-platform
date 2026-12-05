package com.rural.tourism.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import javax.validation.constraints.*;
import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public class SpotCreateRequest {

    @NotNull(message = "请选择景点所属分类")
    private Long categoryId;

    @NotBlank(message = "景点名称不能为空")
    @Size(max = 100, message = "景点名称不能超过100字")
    private String name;

    @NotBlank(message = "封面图片不能为空")
    @Size(max = 255, message = "封面图片路径过长")
    private String coverImg;

    @Size(max = 2000, message = "轮播图数据过长")
    private String images;

    @NotBlank(message = "详细地址不能为空")
    @Size(max = 255, message = "详细地址不能超过255字")
    private String address;

    @DecimalMin(value = "-90.0", message = "纬度范围需在 -90 到 90 之间")
    @DecimalMax(value = "90.0", message = "纬度范围需在 -90 到 90 之间")
    private BigDecimal latitude;

    @DecimalMin(value = "-180.0", message = "经度范围需在 -180 到 180 之间")
    @DecimalMax(value = "180.0", message = "经度范围需在 -180 到 180 之间")
    private BigDecimal longitude;

    @Size(max = 100, message = "开放时间说明不能超过100字")
    private String openTime;

    @DecimalMin(value = "0.00", message = "参考门票价格不能为负数")
    private BigDecimal price;

    @Size(max = 20, message = "咨询电话不能超过20位")
    private String phone;

    @Size(max = 255, message = "简介不能超过255字")
    private String summary;

    @Size(max = 5000, message = "详细介绍不能超过5000字")
    private String description;

    @Min(value = 0, message = "状态只能为0或1")
    @Max(value = 1, message = "状态只能为0或1")
    private Integer status;

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCoverImg() { return coverImg; }
    public void setCoverImg(String coverImg) { this.coverImg = coverImg; }
    public String getImages() { return images; }
    public void setImages(String images) { this.images = images; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public BigDecimal getLatitude() { return latitude; }
    public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }
    public String getOpenTime() { return openTime; }
    public void setOpenTime(String openTime) { this.openTime = openTime; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
