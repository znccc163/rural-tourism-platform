package com.rural.tourism.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rural.tourism.common.BusinessException;
import com.rural.tourism.common.GeoUtil;
import com.rural.tourism.dto.SpotCreateRequest;
import com.rural.tourism.dto.SpotUpdateRequest;
import com.rural.tourism.entity.*;
import com.rural.tourism.mapper.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
public class ScenicSpotService {

    private final ScenicSpotMapper spotMapper;
    private final ScenicCategoryMapper categoryMapper;
    private final ScenicScheduleMapper scheduleMapper;
    private final UserFavoriteMapper favoriteMapper;
    private final SysBannerNoticeMapper bannerNoticeMapper;
    private final RecommendationService recommendationService;

    public ScenicSpotService(ScenicSpotMapper spotMapper,
                             ScenicCategoryMapper categoryMapper,
                             ScenicScheduleMapper scheduleMapper,
                             UserFavoriteMapper favoriteMapper,
                             SysBannerNoticeMapper bannerNoticeMapper,
                             RecommendationService recommendationService) {
        this.spotMapper = spotMapper;
        this.categoryMapper = categoryMapper;
        this.scheduleMapper = scheduleMapper;
        this.favoriteMapper = favoriteMapper;
        this.bannerNoticeMapper = bannerNoticeMapper;
        this.recommendationService = recommendationService;
    }

    public Map<String, Object> getHomeData() {
        List<SysBannerNotice> banners = bannerNoticeMapper.selectList(
                new LambdaQueryWrapper<SysBannerNotice>()
                        .eq(SysBannerNotice::getType, 1)
                        .eq(SysBannerNotice::getStatus, 1)
                        .orderByAsc(SysBannerNotice::getSortOrder)
        );
        List<SysBannerNotice> notices = bannerNoticeMapper.selectList(
                new LambdaQueryWrapper<SysBannerNotice>()
                        .eq(SysBannerNotice::getType, 2)
                        .eq(SysBannerNotice::getStatus, 1)
                        .orderByAsc(SysBannerNotice::getSortOrder)
        );
        List<ScenicCategory> categories = categoryMapper.selectList(
                new LambdaQueryWrapper<ScenicCategory>()
                        .eq(ScenicCategory::getStatus, 1)
                        .orderByAsc(ScenicCategory::getSortOrder)
        );
        List<ScenicSpot> hotSpots = spotMapper.selectList(
                new LambdaQueryWrapper<ScenicSpot>()
                        .eq(ScenicSpot::getStatus, 1)
                        .orderByDesc(ScenicSpot::getViewCount)
                        .last("LIMIT 6")
        );

        Map<String, Object> data = new HashMap<>();
        data.put("banners", banners);
        data.put("notices", notices);
        data.put("categories", categories);
        data.put("hotSpots", hotSpots);
        return data;
    }

    public Page<ScenicSpot> listActiveSpots(Long categoryId, String keyword, int page, int size) {
        String cleanKeyword = keyword != null ? keyword.trim() : null;
        LambdaQueryWrapper<ScenicSpot> wrapper = new LambdaQueryWrapper<ScenicSpot>()
                .eq(ScenicSpot::getStatus, 1)
                .eq(categoryId != null, ScenicSpot::getCategoryId, categoryId)
                .and(cleanKeyword != null && !cleanKeyword.isEmpty(),
                        w -> w.like(ScenicSpot::getName, cleanKeyword)
                                .or().like(ScenicSpot::getSummary, cleanKeyword))
                .orderByDesc(ScenicSpot::getViewCount);
        return spotMapper.selectPage(new Page<>(Math.max(1, page), Math.min(Math.max(1, size), 50)), wrapper);
    }

    public List<Map<String, Object>> getNearbySpots(double lat, double lng) {
        List<ScenicSpot> spots = spotMapper.selectList(
                new LambdaQueryWrapper<ScenicSpot>().eq(ScenicSpot::getStatus, 1)
        );
        List<Map<String, Object>> result = new ArrayList<>();
        for (ScenicSpot s : spots) {
            double sLat = s.getLatitude() != null ? s.getLatitude().doubleValue() : 30.259244;
            double sLng = s.getLongitude() != null ? s.getLongitude().doubleValue() : 120.129021;
            double dist = GeoUtil.distanceKm(lat, lng, sLat, sLng);
            Map<String, Object> item = new HashMap<>();
            item.put("spot", s);
            item.put("latitude", sLat);
            item.put("longitude", sLng);
            item.put("distanceKm", dist);
            result.add(item);
        }
        result.sort(Comparator.comparingDouble(a -> (Double) a.get("distanceKm")));
        return result;
    }

    public Map<String, Object> getMpSpotDetail(Long id, Long currentUserId) {
        ScenicSpot spot = spotMapper.selectById(id);
        if (spot == null || spot.getStatus() == null || spot.getStatus() != 1) {
            throw new BusinessException(404, "景点不存在或已下架");
        }
        spotMapper.incrementViewCount(id);

        List<ScenicSchedule> schedules = scheduleMapper.selectList(
                new LambdaQueryWrapper<ScenicSchedule>()
                        .eq(ScenicSchedule::getSpotId, id)
                        .eq(ScenicSchedule::getStatus, 1)
                        .ge(ScenicSchedule::getPlayDate, LocalDate.now())
                        .le(ScenicSchedule::getPlayDate, LocalDate.now().plusDays(7))
                        .orderByAsc(ScenicSchedule::getPlayDate, ScenicSchedule::getId)
        );

        boolean favorited = false;
        if (currentUserId != null) {
            Long cnt = favoriteMapper.selectCount(
                    new LambdaQueryWrapper<UserFavorite>()
                            .eq(UserFavorite::getUserId, currentUserId)
                            .eq(UserFavorite::getSpotId, id)
            );
            favorited = cnt != null && cnt > 0;
        }

        Map<String, Object> data = new HashMap<>();
        data.put("spot", spot);
        data.put("schedules", schedules);
        data.put("favorited", favorited);
        return data;
    }

    public Page<ScenicSpot> adminPageSpots(String keyword, Long categoryId, Integer status, int page, int size) {
        String cleanKeyword = keyword != null ? keyword.trim() : null;
        LambdaQueryWrapper<ScenicSpot> wrapper = new LambdaQueryWrapper<ScenicSpot>()
                .eq(categoryId != null, ScenicSpot::getCategoryId, categoryId)
                .eq(status != null, ScenicSpot::getStatus, status)
                .like(cleanKeyword != null && !cleanKeyword.isEmpty(), ScenicSpot::getName, cleanKeyword)
                .orderByDesc(ScenicSpot::getId);
        return spotMapper.selectPage(new Page<>(Math.max(1, page), Math.min(Math.max(1, size), 100)), wrapper);
    }

    public ScenicSpot createSpot(SpotCreateRequest req) {
        ensureCategoryExists(req.getCategoryId());
        ScenicSpot spot = new ScenicSpot();
        spot.setCategoryId(req.getCategoryId());
        spot.setName(req.getName().trim());
        spot.setCoverImg(req.getCoverImg().trim());
        spot.setImages(req.getImages());
        spot.setAddress(req.getAddress().trim());
        spot.setLatitude(req.getLatitude() != null ? req.getLatitude() : new BigDecimal("30.259244"));
        spot.setLongitude(req.getLongitude() != null ? req.getLongitude() : new BigDecimal("120.129021"));
        spot.setOpenTime(hasText(req.getOpenTime()) ? req.getOpenTime().trim() : "08:30-17:30");
        spot.setPrice(req.getPrice() != null ? req.getPrice() : BigDecimal.ZERO);
        spot.setPhone(req.getPhone() != null ? req.getPhone().trim() : null);
        spot.setSummary(req.getSummary() != null ? req.getSummary().trim() : null);
        spot.setDescription(req.getDescription());
        spot.setViewCount(0);
        spot.setStatus(req.getStatus() != null ? req.getStatus() : 1);

        spotMapper.insert(spot);
        recommendationService.evictAllCache();
        return spot;
    }

    public void updateSpot(Long id, SpotUpdateRequest req) {
        ScenicSpot existing = spotMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "景点不存在");
        }
        ScenicSpot update = new ScenicSpot();
        update.setId(id);
        if (req.getCategoryId() != null) {
            ensureCategoryExists(req.getCategoryId());
            update.setCategoryId(req.getCategoryId());
        }
        if (req.getName() != null) {
            if (!hasText(req.getName())) {
                throw new BusinessException(400, "景点名称不能为空");
            }
            update.setName(req.getName().trim());
        }
        if (req.getCoverImg() != null) {
            if (!hasText(req.getCoverImg())) {
                throw new BusinessException(400, "封面图片不能为空");
            }
            update.setCoverImg(req.getCoverImg().trim());
        }
        if (req.getImages() != null) {
            update.setImages(req.getImages());
        }
        if (req.getAddress() != null) {
            if (!hasText(req.getAddress())) {
                throw new BusinessException(400, "详细地址不能为空");
            }
            update.setAddress(req.getAddress().trim());
        }
        if (req.getLatitude() != null) {
            update.setLatitude(req.getLatitude());
        }
        if (req.getLongitude() != null) {
            update.setLongitude(req.getLongitude());
        }
        if (req.getOpenTime() != null) {
            update.setOpenTime(req.getOpenTime().trim());
        }
        if (req.getPrice() != null) {
            update.setPrice(req.getPrice());
        }
        if (req.getPhone() != null) {
            update.setPhone(req.getPhone().trim());
        }
        if (req.getSummary() != null) {
            update.setSummary(req.getSummary().trim());
        }
        if (req.getDescription() != null) {
            update.setDescription(req.getDescription());
        }
        if (req.getStatus() != null) {
            update.setStatus(req.getStatus());
        }
        spotMapper.updateById(update);
        recommendationService.evictAllCache();
    }

    public void updateSpotStatus(Long id, Integer status) {
        ScenicSpot existing = spotMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "景点不存在");
        }
        ScenicSpot update = new ScenicSpot();
        update.setId(id);
        update.setStatus(status);
        spotMapper.updateById(update);
        recommendationService.evictAllCache();
    }

    public void deleteSpot(Long id) {
        ScenicSpot existing = spotMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "景点不存在");
        }
        spotMapper.deleteById(id);
        recommendationService.evictAllCache();
    }

    private void ensureCategoryExists(Long categoryId) {
        if (categoryId == null || categoryMapper.selectById(categoryId) == null) {
            throw new BusinessException(400, "所属景点分类不存在");
        }
    }

    private boolean hasText(String val) {
        return val != null && !val.trim().isEmpty();
    }
}
