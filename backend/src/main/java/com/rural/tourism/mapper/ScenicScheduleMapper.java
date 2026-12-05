package com.rural.tourism.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.rural.tourism.entity.ScenicSchedule;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface ScenicScheduleMapper extends BaseMapper<ScenicSchedule> {

    /**
     * 原子扣减剩余名额（防超卖核心SQL）
     */
    @Update("UPDATE scenic_schedule SET remain_count = remain_count - #{count} " +
            "WHERE id = #{id} AND status = 1 AND remain_count >= #{count}")
    int deductRemainCount(@Param("id") Long id, @Param("count") int count);

    /**
     * 取消预约后回滚名额（不超过最大接待上限）
     */
    @Update("UPDATE scenic_schedule SET remain_count = LEAST(total_count, remain_count + #{count}) " +
            "WHERE id = #{id}")
    int rollbackRemainCount(@Param("id") Long id, @Param("count") int count);
}
