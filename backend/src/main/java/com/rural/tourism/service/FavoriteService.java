package com.rural.tourism.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rural.tourism.common.BusinessException;
import com.rural.tourism.entity.ScenicSpot;
import com.rural.tourism.entity.UserFavorite;
import com.rural.tourism.mapper.ScenicSpotMapper;
import com.rural.tourism.mapper.UserFavoriteMapper;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class FavoriteService {

    private final UserFavoriteMapper favoriteMapper;
    private final ScenicSpotMapper spotMapper;
    private final RecommendationService recommendationService;

    public FavoriteService(UserFavoriteMapper favoriteMapper,
                           ScenicSpotMapper spotMapper,
                           RecommendationService recommendationService) {
        this.favoriteMapper = favoriteMapper;
        this.spotMapper = spotMapper;
        this.recommendationService = recommendationService;
    }

    public boolean toggleFavorite(Long userId, Long spotId) {
        LambdaQueryWrapper<UserFavorite> wrapper = new LambdaQueryWrapper<UserFavorite>()
                .eq(UserFavorite::getUserId, userId)
                .eq(UserFavorite::getSpotId, spotId);
        UserFavorite existed = favoriteMapper.selectOne(wrapper);
        boolean favorited;
        if (existed != null) {
            favoriteMapper.deleteById(existed.getId());
            favorited = false;
        } else {
            if (spotMapper.selectById(spotId) == null) {
                throw new BusinessException(404, "景点不存在");
            }
            UserFavorite fav = new UserFavorite();
            fav.setUserId(userId);
            fav.setSpotId(spotId);
            favoriteMapper.insert(fav);
            favorited = true;
        }
        recommendationService.evictUserCache(userId);
        return favorited;
    }

    public List<ScenicSpot> listMyFavorites(Long userId) {
        List<UserFavorite> favs = favoriteMapper.selectList(
                new LambdaQueryWrapper<UserFavorite>()
                        .eq(UserFavorite::getUserId, userId)
                        .orderByDesc(UserFavorite::getCreateTime)
        );
        if (favs.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> spotIds = favs.stream().map(UserFavorite::getSpotId).collect(Collectors.toList());
        return spotMapper.selectBatchIds(spotIds);
    }
}
