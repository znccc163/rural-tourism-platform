package com.rural.tourism.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rural.tourism.cache.CacheService;
import com.rural.tourism.dto.RecommendationItem;
import com.rural.tourism.dto.UserSpotInteraction;
import com.rural.tourism.entity.ScenicCategory;
import com.rural.tourism.entity.ScenicSpot;
import com.rural.tourism.mapper.BookingOrderMapper;
import com.rural.tourism.mapper.ScenicCategoryMapper;
import com.rural.tourism.mapper.ScenicSpotMapper;
import com.rural.tourism.mapper.SpotReviewMapper;
import com.rural.tourism.mapper.UserFavoriteMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 个性化乡村景点混合推荐服务（优化版）：
 * 1. 轻量投影聚合查询代替全表拉取实体大字段，避免大数据量下 OOM
 * 2. 定时预计算 Item-CF 余弦相似度矩阵与景点口碑快照，在线请求无需重复计算矩阵
 * 3. 基于 CacheService（Redis / 内存降级）缓存用户推荐结果，支持精准缓存失效
 */
@Service
public class RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);
    private static final String USER_REC_PREFIX = "rec:user:";

    private final ScenicSpotMapper spotMapper;
    private final ScenicCategoryMapper categoryMapper;
    private final BookingOrderMapper orderMapper;
    private final UserFavoriteMapper favoriteMapper;
    private final SpotReviewMapper reviewMapper;
    private final CacheService cacheService;
    private final ObjectMapper objectMapper;
    private final long userCacheTtlSeconds;

    private volatile RecommendationSnapshot cachedSnapshot;
    private final Object snapshotLock = new Object();

    public RecommendationService(ScenicSpotMapper spotMapper,
                                 ScenicCategoryMapper categoryMapper,
                                 BookingOrderMapper orderMapper,
                                 UserFavoriteMapper favoriteMapper,
                                 SpotReviewMapper reviewMapper,
                                 CacheService cacheService,
                                 ObjectMapper objectMapper,
                                 @Value("${app.recommendation.user-cache-ttl-seconds:120}") long userCacheTtlSeconds) {
        this.spotMapper = spotMapper;
        this.categoryMapper = categoryMapper;
        this.orderMapper = orderMapper;
        this.favoriteMapper = favoriteMapper;
        this.reviewMapper = reviewMapper;
        this.cacheService = cacheService;
        this.objectMapper = objectMapper;
        this.userCacheTtlSeconds = Math.max(10L, userCacheTtlSeconds);
    }

    public List<RecommendationItem> recommendForUser(Long currentUserId, int topN) {
        int limit = Math.max(1, Math.min(topN, 10));
        String cacheKey = buildUserCacheKey(currentUserId, limit);
        String cachedJson = cacheService.get(cacheKey);
        if (cachedJson != null) {
            try {
                return objectMapper.readValue(cachedJson, new TypeReference<List<RecommendationItem>>() {});
            } catch (Exception ex) {
                log.warn("反序列化用户推荐缓存失败，重新计算: key={}", cacheKey);
            }
        }

        RecommendationSnapshot snapshot = getOrBuildSnapshot();
        if (snapshot.activeSpots.isEmpty()) {
            return Collections.emptyList();
        }

        List<RecommendationItem> result = scoreWithSnapshot(snapshot, currentUserId, limit);
        try {
            cacheService.set(cacheKey, objectMapper.writeValueAsString(result), userCacheTtlSeconds);
        } catch (Exception ex) {
            log.warn("写入用户推荐缓存失败: key={}, err={}", cacheKey, ex.getMessage());
        }
        return result;
    }

    /**
     * 定时预计算 Item-CF 相似度矩阵与景点口碑热度快照（默认每 5 分钟刷新一次）
     */
    @Scheduled(fixedDelayString = "${app.recommendation.refresh-ms:300000}")
    public void refreshSnapshot() {
        long start = System.currentTimeMillis();
        RecommendationSnapshot next = buildSnapshot();
        this.cachedSnapshot = next;
        cacheService.deleteByPrefix(USER_REC_PREFIX);
        log.info("推荐模型快照预计算完成: activeSpots={}, users={}, cost={}ms",
                next.activeSpots.size(), next.userSpotScores.size(), System.currentTimeMillis() - start);
    }

    public void evictUserCache(Long userId) {
        if (userId != null) {
            cacheService.deleteByPrefix(USER_REC_PREFIX + userId + ":");
        }
    }

    public void evictAllCache() {
        this.cachedSnapshot = null;
        cacheService.deleteByPrefix(USER_REC_PREFIX);
    }

    private RecommendationSnapshot getOrBuildSnapshot() {
        RecommendationSnapshot snapshot = this.cachedSnapshot;
        if (snapshot != null) {
            return snapshot;
        }
        synchronized (snapshotLock) {
            if (this.cachedSnapshot == null) {
                this.cachedSnapshot = buildSnapshot();
            }
            return this.cachedSnapshot;
        }
    }

    private RecommendationSnapshot buildSnapshot() {
        List<ScenicSpot> activeSpots = spotMapper.selectList(
                new LambdaQueryWrapper<ScenicSpot>().eq(ScenicSpot::getStatus, 1)
        );
        if (activeSpots == null) {
            activeSpots = Collections.emptyList();
        }
        List<ScenicCategory> categories = categoryMapper.selectList(null);
        Map<Long, String> catNameMap = (categories == null ? Collections.<ScenicCategory>emptyList() : categories)
                .stream()
                .collect(Collectors.toMap(ScenicCategory::getId, ScenicCategory::getName, (a, b) -> a));

        Map<Long, Map<Long, Double>> userSpotScores = new HashMap<>();
        List<UserSpotInteraction> bookingList = safeList(orderMapper.selectBookingInteractions());
        for (UserSpotInteraction item : bookingList) {
            if (item.getUserId() == null || item.getSpotId() == null) continue;
            long count = item.getCnt() != null ? item.getCnt() : 1L;
            userSpotScores
                    .computeIfAbsent(item.getUserId(), k -> new HashMap<>())
                    .merge(item.getSpotId(), 5.0 * count, Double::sum);
        }

        List<UserSpotInteraction> favList = safeList(favoriteMapper.selectFavoriteInteractions());
        for (UserSpotInteraction item : favList) {
            if (item.getUserId() == null || item.getSpotId() == null) continue;
            userSpotScores
                    .computeIfAbsent(item.getUserId(), k -> new HashMap<>())
                    .merge(item.getSpotId(), 3.0, Double::sum);
        }

        Map<Long, List<Integer>> spotRatings = new HashMap<>();
        List<UserSpotInteraction> reviewList = safeList(reviewMapper.selectReviewInteractions());
        for (UserSpotInteraction item : reviewList) {
            if (item.getUserId() == null || item.getSpotId() == null || item.getRating() == null) continue;
            spotRatings.computeIfAbsent(item.getSpotId(), k -> new ArrayList<>()).add(item.getRating());
            userSpotScores
                    .computeIfAbsent(item.getUserId(), k -> new HashMap<>())
                    .merge(item.getSpotId(), item.getRating().doubleValue(), Double::sum);
        }

        Map<Long, Double> spotAvgRatings = new HashMap<>();
        for (Map.Entry<Long, List<Integer>> e : spotRatings.entrySet()) {
            double avg = e.getValue().stream().mapToInt(Integer::intValue).average().orElse(4.5);
            spotAvgRatings.put(e.getKey(), avg);
        }

        Map<Long, ScenicSpot> spotMap = activeSpots.stream()
                .collect(Collectors.toMap(ScenicSpot::getId, s -> s, (a, b) -> a));

        int maxViews = activeSpots.stream()
                .mapToInt(s -> s.getViewCount() == null ? 0 : s.getViewCount())
                .max().orElse(1);
        if (maxViews <= 0) {
            maxViews = 1;
        }

        Map<Long, Map<Long, Double>> itemSimMatrix = buildItemSimilarityMatrix(activeSpots, userSpotScores);
        return new RecommendationSnapshot(activeSpots, spotMap, catNameMap, userSpotScores, spotAvgRatings, itemSimMatrix, maxViews);
    }

    private List<RecommendationItem> scoreWithSnapshot(RecommendationSnapshot snapshot, Long currentUserId, int topN) {
        Map<Long, Double> currentUserPrefs = currentUserId != null
                ? snapshot.userSpotScores.getOrDefault(currentUserId, Collections.emptyMap())
                : Collections.emptyMap();

        Map<Long, Double> categoryAffinity = new HashMap<>();
        for (Map.Entry<Long, Double> e : currentUserPrefs.entrySet()) {
            ScenicSpot s = snapshot.spotMap.get(e.getKey());
            if (s != null && s.getCategoryId() != null) {
                categoryAffinity.merge(s.getCategoryId(), e.getValue(), Double::sum);
            }
        }

        List<RecommendationItem> scoredList = new ArrayList<>(snapshot.activeSpots.size());
        for (ScenicSpot candidate : snapshot.activeSpots) {
            double cfScore = 0.0;
            if (!currentUserPrefs.isEmpty()) {
                Map<Long, Double> simRow = snapshot.itemSimilarityMatrix.getOrDefault(candidate.getId(), Collections.emptyMap());
                for (Map.Entry<Long, Double> interacted : currentUserPrefs.entrySet()) {
                    if (interacted.getKey().equals(candidate.getId())) continue;
                    double sim = simRow.getOrDefault(interacted.getKey(), 0.0);
                    cfScore += sim * interacted.getValue();
                }
            }

            double catScore = categoryAffinity.getOrDefault(candidate.getCategoryId(), 0.0) * 0.4;
            double avgRating = snapshot.spotAvgRatings.getOrDefault(candidate.getId(), 4.5);
            double heatScore = ((candidate.getViewCount() == null ? 0 : candidate.getViewCount()) / (double) snapshot.maxViews) * 3.0
                    + (avgRating / 5.0) * 2.0;

            double noveltyFactor = currentUserPrefs.containsKey(candidate.getId()) ? 0.85 : 1.0;
            double finalScore = Math.round((cfScore * 2.0 + catScore + heatScore) * noveltyFactor * 100.0) / 100.0;

            String reason;
            if (cfScore > 0.3) {
                reason = "协同过滤：与您喜欢的乡村景点高度相似";
            } else if (catScore > 0.5) {
                String cName = snapshot.catNameMap.getOrDefault(candidate.getCategoryId(), "特色");
                reason = "偏好匹配：符合您常关注的「" + cName + "」类目";
            } else {
                reason = "口碑热度：本地高人气乡村游玩推荐";
            }

            scoredList.add(new RecommendationItem(candidate, finalScore, reason, Math.round(avgRating * 10.0) / 10.0));
        }

        scoredList.sort((a, b) -> Double.compare(b.getScore(), a.getScore()));
        return new ArrayList<>(scoredList.subList(0, Math.min(topN, scoredList.size())));
    }

    /**
     * 基于倒排索引预计算景点间余弦相似度矩阵（仅遍历共同交互用户，降低时间复杂度）
     */
    private Map<Long, Map<Long, Double>> buildItemSimilarityMatrix(
            List<ScenicSpot> activeSpots,
            Map<Long, Map<Long, Double>> userSpotScores) {
        Map<Long, Map<Long, Double>> spotUserWeights = new HashMap<>();
        Map<Long, Double> spotNorms = new HashMap<>();

        for (Map.Entry<Long, Map<Long, Double>> userEntry : userSpotScores.entrySet()) {
            Long userId = userEntry.getKey();
            for (Map.Entry<Long, Double> spotEntry : userEntry.getValue().entrySet()) {
                Long spotId = spotEntry.getKey();
                double weight = spotEntry.getValue();
                spotUserWeights.computeIfAbsent(spotId, k -> new HashMap<>()).put(userId, weight);
                spotNorms.merge(spotId, weight * weight, Double::sum);
            }
        }
        spotNorms.replaceAll((k, v) -> Math.sqrt(v));

        Map<Long, Map<Long, Double>> matrix = new HashMap<>();
        int n = activeSpots.size();
        for (int i = 0; i < n; i++) {
            Long spotA = activeSpots.get(i).getId();
            Map<Long, Double> usersA = spotUserWeights.get(spotA);
            double normA = spotNorms.getOrDefault(spotA, 0.0);
            if (usersA == null || normA == 0.0) continue;

            for (int j = i + 1; j < n; j++) {
                Long spotB = activeSpots.get(j).getId();
                Map<Long, Double> usersB = spotUserWeights.get(spotB);
                double normB = spotNorms.getOrDefault(spotB, 0.0);
                if (usersB == null || normB == 0.0) continue;

                Map<Long, Double> smaller = usersA.size() <= usersB.size() ? usersA : usersB;
                Map<Long, Double> larger = usersA.size() <= usersB.size() ? usersB : usersA;
                double dot = 0.0;
                for (Map.Entry<Long, Double> ue : smaller.entrySet()) {
                    Double other = larger.get(ue.getKey());
                    if (other != null) {
                        dot += ue.getValue() * other;
                    }
                }
                if (dot > 0.0) {
                    double sim = dot / (normA * normB);
                    matrix.computeIfAbsent(spotA, k -> new HashMap<>()).put(spotB, sim);
                    matrix.computeIfAbsent(spotB, k -> new HashMap<>()).put(spotA, sim);
                }
            }
        }
        return matrix;
    }

    private String buildUserCacheKey(Long userId, int limit) {
        return USER_REC_PREFIX + (userId != null ? userId : "anon") + ":" + limit;
    }

    private <T> List<T> safeList(List<T> list) {
        return list != null ? list : Collections.emptyList();
    }

    private static final class RecommendationSnapshot {
        final List<ScenicSpot> activeSpots;
        final Map<Long, ScenicSpot> spotMap;
        final Map<Long, String> catNameMap;
        final Map<Long, Map<Long, Double>> userSpotScores;
        final Map<Long, Double> spotAvgRatings;
        final Map<Long, Map<Long, Double>> itemSimilarityMatrix;
        final int maxViews;

        private RecommendationSnapshot(List<ScenicSpot> activeSpots,
                                       Map<Long, ScenicSpot> spotMap,
                                       Map<Long, String> catNameMap,
                                       Map<Long, Map<Long, Double>> userSpotScores,
                                       Map<Long, Double> spotAvgRatings,
                                       Map<Long, Map<Long, Double>> itemSimilarityMatrix,
                                       int maxViews) {
            this.activeSpots = activeSpots;
            this.spotMap = spotMap;
            this.catNameMap = catNameMap;
            this.userSpotScores = userSpotScores;
            this.spotAvgRatings = spotAvgRatings;
            this.itemSimilarityMatrix = itemSimilarityMatrix;
            this.maxViews = maxViews;
        }
    }
}
