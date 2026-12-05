package com.rural.tourism.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rural.tourism.common.BusinessException;
import com.rural.tourism.dto.CreateReviewRequest;
import com.rural.tourism.entity.BookingOrder;
import com.rural.tourism.entity.SpotReview;
import com.rural.tourism.entity.SysUser;
import com.rural.tourism.mapper.BookingOrderMapper;
import com.rural.tourism.mapper.SpotReviewMapper;
import com.rural.tourism.mapper.SysUserMapper;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReviewService {

    private final SpotReviewMapper reviewMapper;
    private final BookingOrderMapper orderMapper;
    private final SysUserMapper userMapper;
    private final RecommendationService recommendationService;

    public ReviewService(SpotReviewMapper reviewMapper,
                         BookingOrderMapper orderMapper,
                         SysUserMapper userMapper,
                         RecommendationService recommendationService) {
        this.reviewMapper = reviewMapper;
        this.orderMapper = orderMapper;
        this.userMapper = userMapper;
        this.recommendationService = recommendationService;
    }

    public SpotReview createReview(Long userId, CreateReviewRequest req) {
        BookingOrder order = orderMapper.selectById(req.getOrderId());
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BusinessException(403, "未找到属于您的预约订单");
        }
        if (order.getStatus() == null || order.getStatus() != 1) {
            throw new BusinessException(400, "仅已完成核销游玩的订单可提交评价");
        }
        Long existed = reviewMapper.selectCount(
                new LambdaQueryWrapper<SpotReview>().eq(SpotReview::getOrderId, order.getId())
        );
        if (existed != null && existed > 0) {
            throw new BusinessException(400, "该预约订单已评价过，请勿重复提交");
        }

        SpotReview review = new SpotReview();
        review.setOrderId(order.getId());
        review.setUserId(userId);
        review.setSpotId(order.getSpotId());
        review.setRating(req.getRating());
        review.setContent(req.getContent().trim());
        review.setImages(req.getImages());
        review.setStatus(1);
        reviewMapper.insert(review);

        recommendationService.evictUserCache(userId);
        return review;
    }

    public List<Map<String, Object>> listPublicSpotReviews(Long spotId) {
        List<SpotReview> reviews = reviewMapper.selectList(
                new LambdaQueryWrapper<SpotReview>()
                        .eq(SpotReview::getSpotId, spotId)
                        .eq(SpotReview::getStatus, 1)
                        .orderByDesc(SpotReview::getCreateTime)
        );
        Set<Long> userIds = reviews.stream().map(SpotReview::getUserId).collect(Collectors.toSet());
        Map<Long, String> nameMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            for (SysUser u : userMapper.selectBatchIds(userIds)) {
                nameMap.put(u.getId(), u.getNickname());
            }
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (SpotReview r : reviews) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", r.getId());
            m.put("rating", r.getRating());
            m.put("content", r.getContent());
            m.put("images", r.getImages());
            m.put("createTime", r.getCreateTime());
            m.put("nickname", nameMap.getOrDefault(r.getUserId(), "匿名游客"));
            result.add(m);
        }
        return result;
    }

    public Page<SpotReview> adminPageReviews(int page, int size) {
        return reviewMapper.selectPage(
                new Page<>(Math.max(1, page), Math.min(Math.max(1, size), 100)),
                new LambdaQueryWrapper<SpotReview>().orderByDesc(SpotReview::getCreateTime)
        );
    }

    public void updateReviewStatus(Long id, Integer status) {
        if (reviewMapper.selectById(id) == null) {
            throw new BusinessException(404, "评价记录不存在");
        }
        SpotReview r = new SpotReview();
        r.setId(id);
        r.setStatus(status);
        reviewMapper.updateById(r);
    }
}
