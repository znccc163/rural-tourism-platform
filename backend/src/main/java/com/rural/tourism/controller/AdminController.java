package com.rural.tourism.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rural.tourism.annotation.AuditLog;
import com.rural.tourism.annotation.RateLimit;
import com.rural.tourism.common.Result;
import com.rural.tourism.common.UserContext;
import com.rural.tourism.dto.*;
import com.rural.tourism.entity.*;
import com.rural.tourism.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Tag(name = "管理后台运维", description = "数据看板、景点与排班管理、核销导出、用户评价审计接口（仅 ADMIN）")
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final DashboardService dashboardService;
    private final BookingService bookingService;
    private final BookingExportService bookingExportService;
    private final ScenicSpotService spotService;
    private final CategoryService categoryService;
    private final ScheduleService scheduleService;
    private final UserManageService userManageService;
    private final ReviewService reviewService;
    private final BannerNoticeService bannerNoticeService;
    private final FileStorageService fileStorageService;
    private final AuditLogService auditLogService;

    public AdminController(DashboardService dashboardService,
                           BookingService bookingService,
                           BookingExportService bookingExportService,
                           ScenicSpotService spotService,
                           CategoryService categoryService,
                           ScheduleService scheduleService,
                           UserManageService userManageService,
                           ReviewService reviewService,
                           BannerNoticeService bannerNoticeService,
                           FileStorageService fileStorageService,
                           AuditLogService auditLogService) {
        this.dashboardService = dashboardService;
        this.bookingService = bookingService;
        this.bookingExportService = bookingExportService;
        this.spotService = spotService;
        this.categoryService = categoryService;
        this.scheduleService = scheduleService;
        this.userManageService = userManageService;
        this.reviewService = reviewService;
        this.bannerNoticeService = bannerNoticeService;
        this.fileStorageService = fileStorageService;
        this.auditLogService = auditLogService;
    }

    @Operation(summary = "获取运营看板统计摘要")
    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard() {
        return Result.ok(dashboardService.getSummary());
    }

    @Operation(summary = "上传景点/轮播图片（带魔数校验）")
    @RateLimit(prefix = "admin:upload", maxRequests = 30, windowSeconds = 60, byUser = true)
    @AuditLog(module = "文件管理", action = "上传图片", targetType = "UploadFile")
    @PostMapping("/upload")
    public Result<Map<String, String>> uploadImage(@RequestParam("file") MultipartFile file) {
        String url = fileStorageService.uploadImage(file);
        return Result.ok(Collections.singletonMap("url", url));
    }

    @Operation(summary = "导出预约订单 CSV 报表")
    @AuditLog(module = "订单管理", action = "导出预约报表", targetType = "BookingOrder")
    @GetMapping("/bookings/export")
    public void exportBookings(@RequestParam(required = false) Integer status,
                               HttpServletResponse response) throws IOException {
        bookingExportService.exportCsv(status, response);
    }

    // ==================== 景点分类管理 ====================

    @Operation(summary = "查询全部分类")
    @GetMapping("/categories")
    public Result<List<ScenicCategory>> listCategories() {
        return Result.ok(categoryService.listAll());
    }

    @Operation(summary = "新增景点分类")
    @AuditLog(module = "分类管理", action = "新增分类", targetType = "ScenicCategory")
    @PostMapping("/categories")
    public Result<ScenicCategory> addCategory(@Valid @RequestBody CategorySaveRequest req) {
        return Result.ok(categoryService.create(req));
    }

    @Operation(summary = "修改景点分类")
    @AuditLog(module = "分类管理", action = "修改分类", targetType = "ScenicCategory")
    @PutMapping("/categories/{id}")
    public Result<Void> updateCategory(@PathVariable Long id, @Valid @RequestBody CategorySaveRequest req) {
        categoryService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除景点分类")
    @AuditLog(module = "分类管理", action = "删除分类", targetType = "ScenicCategory")
    @DeleteMapping("/categories/{id}")
    public Result<Void> deleteCategory(@PathVariable Long id) {
        categoryService.delete(id);
        return Result.ok();
    }

    // ==================== 乡村景点管理 ====================

    @Operation(summary = "分页查询景点列表")
    @GetMapping("/spots")
    public Result<Page<ScenicSpot>> listSpots(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(spotService.adminPageSpots(keyword, categoryId, status, page, size));
    }

    @Operation(summary = "新增乡村景点")
    @AuditLog(module = "景点管理", action = "新增景点", targetType = "ScenicSpot")
    @PostMapping("/spots")
    public Result<ScenicSpot> addSpot(@Valid @RequestBody SpotCreateRequest req) {
        return Result.ok(spotService.createSpot(req));
    }

    @Operation(summary = "修改乡村景点信息")
    @AuditLog(module = "景点管理", action = "修改景点", targetType = "ScenicSpot")
    @PutMapping("/spots/{id}")
    public Result<Void> updateSpot(@PathVariable Long id, @Valid @RequestBody SpotUpdateRequest req) {
        spotService.updateSpot(id, req);
        return Result.ok();
    }

    @Operation(summary = "变更景点上下架状态")
    @AuditLog(module = "景点管理", action = "变更景点状态", targetType = "ScenicSpot")
    @PutMapping("/spots/{id}/status")
    public Result<Void> updateSpotStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest req) {
        spotService.updateSpotStatus(id, req.getStatus());
        return Result.ok();
    }

    @Operation(summary = "删除乡村景点")
    @AuditLog(module = "景点管理", action = "删除景点", targetType = "ScenicSpot")
    @DeleteMapping("/spots/{id}")
    public Result<Void> deleteSpot(@PathVariable Long id) {
        spotService.deleteSpot(id);
        return Result.ok();
    }

    // ==================== 分时段名额排班管理 ====================

    @Operation(summary = "查询景点排班列表")
    @GetMapping("/schedules")
    public Result<List<ScenicSchedule>> listSchedules(
            @RequestParam(required = false) Long spotId,
            @RequestParam(required = false) String startDate) {
        return Result.ok(scheduleService.listSchedules(spotId, startDate));
    }

    @Operation(summary = "批量生成未来分时段名额")
    @AuditLog(module = "排班管理", action = "批量生成排班", targetType = "ScenicSchedule")
    @PostMapping("/schedules/batch")
    public Result<Integer> batchCreateSchedules(@Valid @RequestBody BatchScheduleRequest req) {
        return Result.ok(scheduleService.batchCreate(req));
    }

    @Operation(summary = "更新排班状态或接待名额")
    @AuditLog(module = "排班管理", action = "修改排班", targetType = "ScenicSchedule")
    @PutMapping("/schedules/{id}")
    public Result<Void> updateSchedule(@PathVariable Long id, @Valid @RequestBody ScheduleUpdateRequest req) {
        scheduleService.updateSchedule(id, req);
        return Result.ok();
    }

    // ==================== 预约订单与核销管理 ====================

    @Operation(summary = "分页查询预约订单")
    @GetMapping("/bookings")
    public Result<Page<BookingOrder>> listBookings(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) Long spotId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(bookingService.adminPageBookings(keyword, status, spotId, page, size));
    }

    @Operation(summary = "核销电子预约码")
    @AuditLog(module = "订单管理", action = "核销订单", targetType = "BookingOrder")
    @PostMapping("/bookings/verify")
    public Result<BookingOrder> verifyBooking(@Valid @RequestBody VerifyBookingRequest req) {
        return Result.ok(bookingService.verifyByCode(req.getVerifyCode()));
    }

    @Operation(summary = "管理员取消预约订单")
    @AuditLog(module = "订单管理", action = "取消订单", targetType = "BookingOrder")
    @PostMapping("/bookings/{id}/cancel")
    public Result<Void> adminCancelBooking(@PathVariable Long id,
                                           @Valid @RequestBody(required = false) CancelBookingRequest req) {
        String reason = req != null ? req.getReason() : null;
        bookingService.cancelBooking(id, UserContext.getUserId(), true, reason);
        return Result.ok();
    }

    // ==================== 用户、评价与轮播公告管理 ====================

    @Operation(summary = "分页查询注册用户")
    @GetMapping("/users")
    public Result<Page<SysUser>> listUsers(@RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "10") int size) {
        return Result.ok(userManageService.adminPageUsers(page, size));
    }

    @Operation(summary = "启用或禁用用户账号")
    @AuditLog(module = "用户管理", action = "变更用户状态", targetType = "SysUser")
    @PutMapping("/users/{id}/status")
    public Result<Void> toggleUserStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest req) {
        userManageService.updateUserStatus(id, UserContext.getUserId(), req.getStatus());
        return Result.ok();
    }

    @Operation(summary = "分页查询游客评价")
    @GetMapping("/reviews")
    public Result<Page<SpotReview>> listReviews(@RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "10") int size) {
        return Result.ok(reviewService.adminPageReviews(page, size));
    }

    @Operation(summary = "审核切换评价显示状态")
    @AuditLog(module = "评价管理", action = "变更评价展示状态", targetType = "SpotReview")
    @PutMapping("/reviews/{id}/status")
    public Result<Void> updateReviewStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest req) {
        reviewService.updateReviewStatus(id, req.getStatus());
        return Result.ok();
    }

    @Operation(summary = "查询轮播图与系统公告列表")
    @GetMapping("/banners")
    public Result<List<SysBannerNotice>> listBanners() {
        return Result.ok(bannerNoticeService.listAll());
    }

    @Operation(summary = "新增轮播图或系统公告")
    @AuditLog(module = "轮播公告", action = "新增轮播公告", targetType = "SysBannerNotice")
    @PostMapping("/banners")
    public Result<SysBannerNotice> addBanner(@Valid @RequestBody BannerNoticeSaveRequest req) {
        return Result.ok(bannerNoticeService.create(req));
    }

    @Operation(summary = "修改轮播图或系统公告")
    @AuditLog(module = "轮播公告", action = "修改轮播公告", targetType = "SysBannerNotice")
    @PutMapping("/banners/{id}")
    public Result<Void> updateBanner(@PathVariable Long id, @Valid @RequestBody BannerNoticeSaveRequest req) {
        bannerNoticeService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除轮播图或系统公告")
    @AuditLog(module = "轮播公告", action = "删除轮播公告", targetType = "SysBannerNotice")
    @DeleteMapping("/banners/{id}")
    public Result<Void> deleteBanner(@PathVariable Long id) {
        bannerNoticeService.delete(id);
        return Result.ok();
    }

    // ==================== 操作审计日志查询 ====================

    @Operation(summary = "分页查询管理员操作审计日志")
    @GetMapping("/audit-logs")
    public Result<Page<SysAuditLog>> listAuditLogs(
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "15") int size) {
        return Result.ok(auditLogService.pageLogs(module, keyword, status, page, size));
    }
}
