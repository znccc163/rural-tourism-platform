package com.rural.tourism.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rural.tourism.entity.BookingOrder;
import com.rural.tourism.entity.ScenicSpot;
import com.rural.tourism.entity.SysUser;
import com.rural.tourism.mapper.BookingOrderMapper;
import com.rural.tourism.mapper.ScenicSpotMapper;
import com.rural.tourism.mapper.SysUserMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    private final SysUserMapper userMapper;
    private final ScenicSpotMapper spotMapper;
    private final BookingOrderMapper orderMapper;

    public DashboardService(SysUserMapper userMapper,
                            ScenicSpotMapper spotMapper,
                            BookingOrderMapper orderMapper) {
        this.userMapper = userMapper;
        this.spotMapper = spotMapper;
        this.orderMapper = orderMapper;
    }

    public Map<String, Object> getSummary() {
        Map<String, Object> result = new HashMap<>();
        result.put("totalUsers", userMapper.selectCount(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getRole, "USER")
        ));
        result.put("totalSpots", spotMapper.selectCount(null));
        result.put("totalBookings", orderMapper.selectCount(null));
        result.put("todayPendingBookings", orderMapper.selectCount(
                new LambdaQueryWrapper<BookingOrder>()
                        .eq(BookingOrder::getPlayDate, LocalDate.now())
                        .eq(BookingOrder::getStatus, 0)
        ));
        result.put("last7DaysTrend", orderMapper.countLast7DaysTrend());
        result.put("topSpots", orderMapper.countTopSpots());

        String[] statusNames = {"待核销", "已完成", "已取消", "已过期"};
        List<Map<String, Object>> statusDist = new ArrayList<>();
        for (int st = 0; st < statusNames.length; st++) {
            Map<String, Object> item = new HashMap<>();
            item.put("name", statusNames[st]);
            item.put("value", orderMapper.selectCount(
                    new LambdaQueryWrapper<BookingOrder>().eq(BookingOrder::getStatus, st)
            ));
            statusDist.add(item);
        }
        result.put("statusDistribution", statusDist);
        return result;
    }
}
