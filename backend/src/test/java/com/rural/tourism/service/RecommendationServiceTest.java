package com.rural.tourism.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.rural.tourism.cache.InMemoryCacheService;
import com.rural.tourism.dto.RecommendationItem;
import com.rural.tourism.dto.UserSpotInteraction;
import com.rural.tourism.entity.ScenicCategory;
import com.rural.tourism.entity.ScenicSpot;
import com.rural.tourism.mapper.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    @Mock
    private ScenicSpotMapper spotMapper;
    @Mock
    private ScenicCategoryMapper categoryMapper;
    @Mock
    private BookingOrderMapper orderMapper;
    @Mock
    private UserFavoriteMapper favoriteMapper;
    @Mock
    private SpotReviewMapper reviewMapper;

    private InMemoryCacheService cacheService;
    private RecommendationService recommendationService;

    private ScenicSpot spot1;
    private ScenicSpot spot2;
    private ScenicSpot spot3;

    @BeforeEach
    void setUp() {
        cacheService = new InMemoryCacheService();
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        recommendationService = new RecommendationService(
                spotMapper, categoryMapper, orderMapper, favoriteMapper, reviewMapper,
                cacheService, mapper, 120
        );

        spot1 = buildSpot(1L, 1L, "草莓采摘园", 300);
        spot2 = buildSpot(2L, 1L, "有机蓝莓谷", 200);
        spot3 = buildSpot(3L, 2L, "高山竹海景区", 900);
    }

    @Test
    void recommendForUser_noActiveSpots_returnsEmptyList() {
        when(spotMapper.selectList(any())).thenReturn(Collections.emptyList());

        List<RecommendationItem> result = recommendationService.recommendForUser(1L, 4);
        assertTrue(result.isEmpty());
    }

    @Test
    void recommendForUser_coldStartAnonymous_ranksByPopularityAndCachesResult() {
        when(spotMapper.selectList(any())).thenReturn(Arrays.asList(spot1, spot2, spot3));
        when(categoryMapper.selectList(null)).thenReturn(Arrays.asList(
                buildCat(1L, "田园采摘"),
                buildCat(2L, "山水观光")
        ));
        when(orderMapper.selectBookingInteractions()).thenReturn(Collections.emptyList());
        when(favoriteMapper.selectFavoriteInteractions()).thenReturn(Collections.emptyList());
        when(reviewMapper.selectReviewInteractions()).thenReturn(Collections.emptyList());

        List<RecommendationItem> first = recommendationService.recommendForUser(null, 4);
        List<RecommendationItem> second = recommendationService.recommendForUser(null, 4);

        assertEquals(3, first.size());
        assertEquals(3L, first.get(0).getSpot().getId());
        assertTrue(first.get(0).getReason().contains("口碑热度"));
        assertEquals(first.size(), second.size());

        // 验证缓存命中，仅查库一次
        verify(spotMapper, times(1)).selectList(any());
        verify(orderMapper, times(1)).selectBookingInteractions();
    }

    @Test
    void recommendForUser_itemCfAndCategoryAffinity_boostsSimilarSpot() {
        when(spotMapper.selectList(any())).thenReturn(Arrays.asList(spot1, spot2, spot3));
        when(categoryMapper.selectList(null)).thenReturn(Arrays.asList(
                buildCat(1L, "田园采摘"),
                buildCat(2L, "山水观光")
        ));

        // 用户 10、11 同时预约了 spot1 和 spot2，形成高 Item-CF 共现；当前用户 99 预约并收藏了 spot1
        when(orderMapper.selectBookingInteractions()).thenReturn(Arrays.asList(
                new UserSpotInteraction(10L, 1L, 1L, null),
                new UserSpotInteraction(10L, 2L, 1L, null),
                new UserSpotInteraction(11L, 1L, 1L, null),
                new UserSpotInteraction(11L, 2L, 1L, null),
                new UserSpotInteraction(99L, 1L, 1L, null)
        ));
        when(favoriteMapper.selectFavoriteInteractions()).thenReturn(Collections.singletonList(
                new UserSpotInteraction(99L, 1L, null, null)
        ));
        when(reviewMapper.selectReviewInteractions()).thenReturn(Collections.singletonList(
                new UserSpotInteraction(10L, 2L, null, 5)
        ));

        List<RecommendationItem> recs = recommendationService.recommendForUser(99L, 3);

        assertEquals(3, recs.size());
        assertEquals(2L, recs.get(0).getSpot().getId());
        assertTrue(recs.get(0).getReason().contains("协同过滤"));
    }

    private ScenicSpot buildSpot(Long id, Long categoryId, String name, int viewCount) {
        ScenicSpot s = new ScenicSpot();
        s.setId(id);
        s.setCategoryId(categoryId);
        s.setName(name);
        s.setViewCount(viewCount);
        s.setStatus(1);
        return s;
    }

    private ScenicCategory buildCat(Long id, String name) {
        ScenicCategory c = new ScenicCategory();
        c.setId(id);
        c.setName(name);
        c.setStatus(1);
        return c;
    }
}
