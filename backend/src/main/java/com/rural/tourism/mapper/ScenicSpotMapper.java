package com.rural.tourism.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.rural.tourism.entity.ScenicSpot;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface ScenicSpotMapper extends BaseMapper<ScenicSpot> {

    @Update("UPDATE scenic_spot SET view_count = view_count + 1 WHERE id = #{id}")
    int incrementViewCount(@Param("id") Long id);
}
