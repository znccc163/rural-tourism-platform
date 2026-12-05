package com.rural.tourism.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.rural.tourism.dto.UserSpotInteraction;
import com.rural.tourism.entity.SpotReview;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface SpotReviewMapper extends BaseMapper<SpotReview> {

    @Select("SELECT user_id AS userId, spot_id AS spotId, rating FROM spot_review WHERE status = 1")
    List<UserSpotInteraction> selectReviewInteractions();
}
