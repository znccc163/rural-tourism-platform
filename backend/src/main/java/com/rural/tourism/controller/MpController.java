package com.rural.tourism.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rural.tourism.annotation.RateLimit;
import com.rural.tourism.common.Result;
import com.rural.tourism.common.UserContext;
import com.rural.tourism.dto.CancelBookingRequest;
import com.rural.tourism.dto.CreateBookingRequest;
import com.rural.tourism.dto.CreateReviewRequest;
import com.rural.tourism.dto.RecommendationItem;
import com.rural.tourism.entity.BookingOrder;
import com.rural.tourism.entity.ScenicSpot;
import com.rural.tourism.entity.SpotReview;
import com.rural.tourism.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Tag(name = "小程序游客端", description = "首页聚合、景点导览、个性化推荐、分时预约与评价收藏接口")
@RestController
@RequestMapping("/api/mp")
public class MpController {

    private final ScenicSpotService spotService;
    private final BookingService bookingService;
    private final IdempotencyService idempotencyService;
    private final RecommendationService recommendationService;
    private final ReviewService reviewService;
    private final FavoriteService favoriteService;

    public MpController(ScenicSpotService spotService,
                        BookingService bookingService,
                        IdempotencyService idempotencyService,
                        RecommendationService recommendationService,
                        ReviewService reviewService,
                        FavoriteService favoriteService) {
        this.spotService = spotService;
        this.bookingService = bookingService;
        this.idempotencyService = idempotencyService;
        this.recommendationService = recommendationService;
        this.reviewService = reviewService;
        this.favoriteService = favoriteService;
    }

    @Operation(summary = "个性化混合推荐（Item-CF + 类目偏好 + 缓存快照）")
    @GetMapping("/recommendations")
    public Result<List<RecommendationItem>> recommendations(
            @RequestParam(defaultValue = "4") int limit) {
        return Result.ok(recommendationService.recommendForUser(UserContext.getUserId(), Math.min(limit, 10)));
    }

    @Operation(summary = "附近景点地图导览（Haversine 距离排序）")
    @GetMapping("/spots/nearby")
    public Result<List<Map<String, Object>>> nearbySpots(
            @RequestParam(defaultValue = "30.259244") double lat,
            @RequestParam(defaultValue = "120.129021") double lng) {
        return Result.ok(spotService.getNearbySpots(lat, lng));
    }

    @Operation(summary = "首页轮播图、公告、分类与热门景点聚合")
    @GetMapping("/home")
    public Result<Map<String, Object>> home() {
        return Result.ok(spotService.getHomeData());
    }

    @Operation(summary = "分页查询上架乡村景点")
    @GetMapping("/spots")
    public Result<Page<ScenicSpot>> listSpots(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(spotService.listActiveSpots(categoryId, keyword, page, size));
    }

    @Operation(summary = "获取景点详情与未来7天排班库存")
    @GetMapping("/spots/{id}")
    public Result<Map<String, Object>> spotDetail(@PathVariable Long id) {
        return Result.ok(spotService.getMpSpotDetail(id, UserContext.getUserId()));
    }

    @Operation(summary = "获取预约下单防重提交幂等令牌")
    @GetMapping("/bookings/token")
    public Result<Map<String, String>> issueBookingToken() {
        String token = idempotencyService.issueBookingToken(UserContext.getUserId());
        return Result.ok(Collections.singletonMap("token", token));
    }

    @Operation(summary = "提交预约下单（事务原子扣减防超卖 + 幂等防重 + 限流）")
    @RateLimit(prefix = "mp:booking", maxRequests = 120, windowSeconds = 10, byUser = true)
    @PostMapping("/bookings")
    public Result<BookingOrder> createBooking(
            @Valid @RequestBody CreateBookingRequest req,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey) {
        Long userId = UserContext.getUserId();
        BookingOrder order = idempotencyService.executeBooking(
                userId,
                idempotencyKey,
                req,
                () -> bookingService.createBooking(userId, req)
        );
        return Result.ok(order);
    }

    @Operation(summary = "查询我的预约订单列表")
    @GetMapping("/bookings")
    public Result<List<Map<String, Object>>> myBookings(@RequestParam(required = false) Integer status) {
        return Result.ok(bookingService.listMyBookings(UserContext.getUserId(), status));
    }

    @Operation(summary = "查询预约订单详情与电子核销码")
    @GetMapping("/bookings/{id}")
    public Result<Map<String, Object>> bookingDetail(@PathVariable Long id) {
        return Result.ok(bookingService.getBookingDetail(UserContext.getUserId(), id));
    }

    @Operation(summary = "游客取消预约订单（原子回滚名额）")
    @PostMapping("/bookings/{id}/cancel")
    public Result<Void> cancelBooking(@PathVariable Long id,
                                      @Valid @RequestBody(required = false) CancelBookingRequest req) {
        String reason = req != null ? req.getReason() : null;
        bookingService.cancelBooking(id, UserContext.getUserId(), false, reason);
        return Result.ok();
    }

    @Operation(summary = "发表游玩评价（仅已完成核销订单）")
    @RateLimit(prefix = "mp:review", maxRequests = 20, windowSeconds = 60, byUser = true)
    @PostMapping("/reviews")
    public Result<SpotReview> createReview(@Valid @RequestBody CreateReviewRequest req) {
        return Result.ok(reviewService.createReview(UserContext.getUserId(), req));
    }

    @Operation(summary = "获取景点公开评价列表")
    @GetMapping("/spots/{id}/reviews")
    public Result<List<Map<String, Object>>> listSpotReviews(@PathVariable Long id) {
        return Result.ok(reviewService.listPublicSpotReviews(id));
    }

    @Operation(summary = "收藏 / 取消收藏景点")
    @PostMapping("/favorites/{spotId}")
    public Result<Map<String, Boolean>> toggleFavorite(@PathVariable Long spotId) {
        boolean favorited = favoriteService.toggleFavorite(UserContext.getUserId(), spotId);
        return Result.ok(Collections.singletonMap("favorited", favorited));
    }

    @Operation(summary = "查询我的收藏景点列表")
    @GetMapping("/favorites")
    public Result<List<ScenicSpot>> myFavorites() {
        return Result.ok(favoriteService.listMyFavorites(UserContext.getUserId()));
    }
}
