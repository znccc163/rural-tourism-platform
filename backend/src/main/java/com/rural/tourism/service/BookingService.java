package com.rural.tourism.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rural.tourism.common.BusinessException;
import com.rural.tourism.dto.CreateBookingRequest;
import com.rural.tourism.entity.BookingOrder;
import com.rural.tourism.entity.ScenicSchedule;
import com.rural.tourism.entity.ScenicSpot;
import com.rural.tourism.mapper.BookingOrderMapper;
import com.rural.tourism.mapper.ScenicScheduleMapper;
import com.rural.tourism.mapper.ScenicSpotMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BookingService {

    private final ScenicScheduleMapper scheduleMapper;
    private final ScenicSpotMapper spotMapper;
    private final BookingOrderMapper orderMapper;
    private final RecommendationService recommendationService;

    public BookingService(ScenicScheduleMapper scheduleMapper,
                          ScenicSpotMapper spotMapper,
                          BookingOrderMapper orderMapper,
                          RecommendationService recommendationService) {
        this.scheduleMapper = scheduleMapper;
        this.spotMapper = spotMapper;
        this.orderMapper = orderMapper;
        this.recommendationService = recommendationService;
    }

    /**
     * 核心预约下单：数据库事务 + 原子条件更新防超卖
     */
    @Transactional(rollbackFor = Exception.class)
    public BookingOrder createBooking(Long userId, CreateBookingRequest req) {
        ScenicSchedule schedule = scheduleMapper.selectById(req.getScheduleId());
        if (schedule == null || schedule.getStatus() == null || schedule.getStatus() != 1) {
            throw new BusinessException(400, "该预约时段不存在或已关闭");
        }
        if (schedule.getPlayDate().isBefore(LocalDate.now())) {
            throw new BusinessException(400, "无法预约历史日期的时段");
        }

        ScenicSpot spot = spotMapper.selectById(schedule.getSpotId());
        if (spot == null || spot.getStatus() == null || spot.getStatus() != 1) {
            throw new BusinessException(400, "该景点暂未开放预约");
        }

        int updated = scheduleMapper.deductRemainCount(schedule.getId(), req.getVisitorCount());
        if (updated == 0) {
            throw new BusinessException(400, "该时段剩余名额不足，请减少人数或选择其他时段");
        }

        BigDecimal unitPrice = spot.getPrice() != null ? spot.getPrice() : BigDecimal.ZERO;
        BigDecimal totalAmount = unitPrice.multiply(BigDecimal.valueOf(req.getVisitorCount()));

        BookingOrder order = new BookingOrder();
        order.setOrderNo(buildOrderNo());
        order.setUserId(userId);
        order.setSpotId(spot.getId());
        order.setScheduleId(schedule.getId());
        order.setPlayDate(schedule.getPlayDate());
        order.setTimeSlot(schedule.getTimeSlot());
        order.setVisitorCount(req.getVisitorCount());
        order.setTotalAmount(totalAmount);
        order.setContactName(req.getContactName().trim());
        order.setContactPhone(req.getContactPhone().trim());
        order.setRemark(req.getRemark());
        order.setVerifyCode(buildVerifyCode());
        order.setStatus(0);
        orderMapper.insert(order);

        recommendationService.evictUserCache(userId);
        return order;
    }

    /**
     * 取消预约：防越权校验 + 原子状态更新 + 名额回滚
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancelBooking(Long orderId, Long operatorId, boolean isAdmin, String reason) {
        BookingOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(404, "预约订单不存在");
        }
        if (!isAdmin && !order.getUserId().equals(operatorId)) {
            throw new BusinessException(403, "无权取消他人的预约订单");
        }

        String finalReason = (reason == null || reason.trim().isEmpty())
                ? (isAdmin ? "管理员后台取消" : "游客主动取消")
                : reason.trim();

        int rows = orderMapper.cancelOrderAtomic(orderId, finalReason);
        if (rows == 0) {
            throw new BusinessException(400, "当前订单状态不允许取消（可能已核销、已取消或已过期）");
        }
        scheduleMapper.rollbackRemainCount(order.getScheduleId(), order.getVisitorCount());
        recommendationService.evictUserCache(order.getUserId());
    }

    /**
     * 管理员核销预约码
     */
    @Transactional(rollbackFor = Exception.class)
    public BookingOrder verifyByCode(String verifyCode) {
        if (verifyCode == null || verifyCode.trim().isEmpty()) {
            throw new BusinessException(400, "请输入核销码");
        }
        BookingOrder order = orderMapper.selectOne(
                new LambdaQueryWrapper<BookingOrder>().eq(BookingOrder::getVerifyCode, verifyCode.trim().toUpperCase())
        );
        if (order == null) {
            throw new BusinessException(404, "未找到对应的预约核销码");
        }
        int rows = orderMapper.verifyOrderAtomic(order.getId());
        if (rows == 0) {
            throw new BusinessException(400, "该订单不可核销，请确认是否已核销、已取消或已过期");
        }
        return orderMapper.selectById(order.getId());
    }

    public List<Map<String, Object>> listMyBookings(Long userId, Integer status) {
        List<BookingOrder> orders = orderMapper.selectList(
                new LambdaQueryWrapper<BookingOrder>()
                        .eq(BookingOrder::getUserId, userId)
                        .eq(status != null, BookingOrder::getStatus, status)
                        .orderByDesc(BookingOrder::getCreateTime)
        );
        return attachSpotInfo(orders);
    }

    public Map<String, Object> getBookingDetail(Long userId, Long orderId) {
        BookingOrder order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(404, "预约订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权查看他人订单");
        }
        ScenicSpot spot = spotMapper.selectById(order.getSpotId());
        Map<String, Object> item = new HashMap<>();
        item.put("order", order);
        item.put("spot", spot);
        return item;
    }

    public Page<BookingOrder> adminPageBookings(String keyword, Integer status, Long spotId, int page, int size) {
        String cleanKeyword = keyword != null ? keyword.trim() : null;
        LambdaQueryWrapper<BookingOrder> wrapper = new LambdaQueryWrapper<BookingOrder>()
                .eq(status != null, BookingOrder::getStatus, status)
                .eq(spotId != null, BookingOrder::getSpotId, spotId)
                .and(cleanKeyword != null && !cleanKeyword.isEmpty(),
                        w -> w.like(BookingOrder::getOrderNo, cleanKeyword)
                                .or().like(BookingOrder::getVerifyCode, cleanKeyword)
                                .or().like(BookingOrder::getContactPhone, cleanKeyword))
                .orderByDesc(BookingOrder::getCreateTime);
        return orderMapper.selectPage(new Page<>(Math.max(1, page), Math.min(Math.max(1, size), 100)), wrapper);
    }

    /**
     * 每日凌晨 00:05 自动扫描并关闭过期未核销订单
     */
    @Scheduled(cron = "0 5 0 * * ?")
    public void expireOverdueBookings() {
        orderMapper.expireOverdueOrders();
    }

    private List<Map<String, Object>> attachSpotInfo(List<BookingOrder> orders) {
        if (orders == null || orders.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> spotIds = orders.stream().map(BookingOrder::getSpotId).collect(Collectors.toSet());
        Map<Long, ScenicSpot> spotMap = spotMapper.selectBatchIds(spotIds)
                .stream().collect(Collectors.toMap(ScenicSpot::getId, s -> s));

        List<Map<String, Object>> list = new ArrayList<>();
        for (BookingOrder o : orders) {
            ScenicSpot s = spotMap.get(o.getSpotId());
            Map<String, Object> item = new HashMap<>();
            item.put("order", o);
            item.put("spotName", s != null ? s.getName() : "未知景点");
            item.put("spotCover", s != null ? s.getCoverImg() : "");
            item.put("spotAddress", s != null ? s.getAddress() : "");
            list.add(item);
        }
        return list;
    }

    private String buildOrderNo() {
        String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "RT" + ts + suffix;
    }

    private String buildVerifyCode() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }
}
