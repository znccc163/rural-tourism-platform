package com.rural.tourism.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.rural.tourism.dto.UserSpotInteraction;
import com.rural.tourism.entity.BookingOrder;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

public interface BookingOrderMapper extends BaseMapper<BookingOrder> {

    /**
     * 推荐系统轻量聚合查询：仅统计有效预约（非取消）的用户-景点频次，避免全表加载大字段
     */
    @Select("SELECT user_id AS userId, spot_id AS spotId, COUNT(*) AS cnt " +
            "FROM booking_order " +
            "WHERE status != 2 " +
            "GROUP BY user_id, spot_id")
    List<UserSpotInteraction> selectBookingInteractions();

    /**
     * 原子取消待核销订单（防止重复取消导致库存多次回滚）
     */
    @Update("UPDATE booking_order SET status = 2, cancel_time = NOW(), cancel_reason = #{reason} " +
            "WHERE id = #{id} AND status = 0")
    int cancelOrderAtomic(@Param("id") Long id, @Param("reason") String reason);

    /**
     * 原子核销待核销订单（防止重复核销）
     */
    @Update("UPDATE booking_order SET status = 1, verify_time = NOW() " +
            "WHERE id = #{id} AND status = 0")
    int verifyOrderAtomic(@Param("id") Long id);

    /**
     * 定时将已过游玩日期且未核销的订单置为已过期
     */
    @Update("UPDATE booking_order SET status = 3 " +
            "WHERE status = 0 AND play_date < CURDATE()")
    int expireOverdueOrders();

    /**
     * 看板统计：近7天预约量趋势
     */
    @Select("SELECT DATE_FORMAT(create_time, '%Y-%m-%d') AS day, COUNT(*) AS count " +
            "FROM booking_order " +
            "WHERE create_time >= DATE_SUB(CURDATE(), INTERVAL 6 DAY) " +
            "GROUP BY DATE_FORMAT(create_time, '%Y-%m-%d') " +
            "ORDER BY day ASC")
    List<Map<String, Object>> countLast7DaysTrend();

    /**
     * 看板统计：热门景点预约排行 Top 5
     */
    @Select("SELECT s.id AS spotId, s.name AS spotName, COUNT(o.id) AS bookingCount " +
            "FROM booking_order o " +
            "JOIN scenic_spot s ON o.spot_id = s.id " +
            "WHERE o.status != 2 " +
            "GROUP BY s.id, s.name " +
            "ORDER BY bookingCount DESC " +
            "LIMIT 5")
    List<Map<String, Object>> countTopSpots();
}
