package com.rural.tourism.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.rural.tourism.dto.UserSpotInteraction;
import com.rural.tourism.entity.UserFavorite;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface UserFavoriteMapper extends BaseMapper<UserFavorite> {

    @Select("SELECT user_id AS userId, spot_id AS spotId FROM user_favorite")
    List<UserSpotInteraction> selectFavoriteInteractions();
}
