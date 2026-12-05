package com.rural.tourism.service;

import com.rural.tourism.common.BusinessException;
import com.rural.tourism.dto.CreateBookingRequest;
import com.rural.tourism.entity.BookingOrder;
import com.rural.tourism.entity.ScenicSchedule;
import com.rural.tourism.entity.ScenicSpot;
import com.rural.tourism.mapper.BookingOrderMapper;
import com.rural.tourism.mapper.ScenicScheduleMapper;
import com.rural.tourism.mapper.ScenicSpotMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private ScenicScheduleMapper scheduleMapper;
    @Mock
    private ScenicSpotMapper spotMapper;
    @Mock
    private BookingOrderMapper orderMapper;
    @Mock
    private RecommendationService recommendationService;

    @InjectMocks
    private BookingService bookingService;

    private ScenicSchedule validSchedule;
    private ScenicSpot activeSpot;
    private CreateBookingRequest validReq;

    @BeforeEach
    void setUp() {
        validSchedule = new ScenicSchedule();
        validSchedule.setId(10L);
        validSchedule.setSpotId(1L);
        validSchedule.setPlayDate(LocalDate.now().plusDays(1));
        validSchedule.setTimeSlot("上午场 08:30-12:00");
        validSchedule.setTotalCount(30);
        validSchedule.setRemainCount(10);
        validSchedule.setStatus(1);

        activeSpot = new ScenicSpot();
        activeSpot.setId(1L);
        activeSpot.setName("青溪生态草莓采摘园");
        activeSpot.setPrice(new BigDecimal("38.00"));
        activeSpot.setStatus(1);

        validReq = new CreateBookingRequest();
        validReq.setScheduleId(10L);
        validReq.setVisitorCount(2);
        validReq.setContactName("张三");
        validReq.setContactPhone("13800138001");
        validReq.setRemark("周末出行");
    }

    @Test
    void createBooking_success_deductsStockAndComputesAmount() {
        when(scheduleMapper.selectById(10L)).thenReturn(validSchedule);
        when(spotMapper.selectById(1L)).thenReturn(activeSpot);
        when(scheduleMapper.deductRemainCount(10L, 2)).thenReturn(1);

        BookingOrder order = bookingService.createBooking(100L, validReq);

        assertNotNull(order);
        assertTrue(order.getOrderNo().startsWith("RT"));
        assertEquals(8, order.getVerifyCode().length());
        assertEquals(new BigDecimal("76.00"), order.getTotalAmount());
        assertEquals(0, order.getStatus());
        assertEquals(100L, order.getUserId());

        verify(orderMapper).insert(any(BookingOrder.class));
        verify(recommendationService).evictUserCache(100L);
    }

    @Test
    void createBooking_oversellPrevented_whenAtomicDeductFails() {
        when(scheduleMapper.selectById(10L)).thenReturn(validSchedule);
        when(spotMapper.selectById(1L)).thenReturn(activeSpot);
        when(scheduleMapper.deductRemainCount(10L, 2)).thenReturn(0);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> bookingService.createBooking(100L, validReq));

        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("名额不足"));
        verify(orderMapper, never()).insert(any());
    }

    @Test
    void createBooking_pastDate_throws400() {
        validSchedule.setPlayDate(LocalDate.now().minusDays(1));
        when(scheduleMapper.selectById(10L)).thenReturn(validSchedule);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> bookingService.createBooking(100L, validReq));
        assertEquals(400, ex.getCode());
        verify(scheduleMapper, never()).deductRemainCount(anyLong(), anyInt());
    }

    @Test
    void createBooking_inactiveSpot_throws400() {
        activeSpot.setStatus(0);
        when(scheduleMapper.selectById(10L)).thenReturn(validSchedule);
        when(spotMapper.selectById(1L)).thenReturn(activeSpot);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> bookingService.createBooking(100L, validReq));
        assertEquals(400, ex.getCode());
        verify(scheduleMapper, never()).deductRemainCount(anyLong(), anyInt());
    }

    @Test
    void cancelBooking_unauthorizedUser_throws403WithoutRollback() {
        BookingOrder order = new BookingOrder();
        order.setId(55L);
        order.setUserId(100L);
        order.setScheduleId(10L);
        order.setVisitorCount(2);
        order.setStatus(0);

        when(orderMapper.selectById(55L)).thenReturn(order);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> bookingService.cancelBooking(55L, 200L, false, "恶意取消"));

        assertEquals(403, ex.getCode());
        verify(orderMapper, never()).cancelOrderAtomic(anyLong(), any());
        verify(scheduleMapper, never()).rollbackRemainCount(anyLong(), anyInt());
    }

    @Test
    void cancelBooking_adminOverride_succeedsAndRollsBackStock() {
        BookingOrder order = new BookingOrder();
        order.setId(55L);
        order.setUserId(100L);
        order.setScheduleId(10L);
        order.setVisitorCount(3);
        order.setStatus(0);

        when(orderMapper.selectById(55L)).thenReturn(order);
        when(orderMapper.cancelOrderAtomic(55L, "管理员后台取消")).thenReturn(1);

        bookingService.cancelBooking(55L, 1L, true, null);

        verify(scheduleMapper).rollbackRemainCount(10L, 3);
        verify(recommendationService).evictUserCache(100L);
    }

    @Test
    void cancelBooking_concurrentDoubleCancel_throws400AndNeverDoubleRollsBack() {
        BookingOrder order = new BookingOrder();
        order.setId(55L);
        order.setUserId(100L);
        order.setScheduleId(10L);
        order.setVisitorCount(2);
        order.setStatus(0);

        when(orderMapper.selectById(55L)).thenReturn(order);
        when(orderMapper.cancelOrderAtomic(55L, "游客主动取消")).thenReturn(0);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> bookingService.cancelBooking(55L, 100L, false, null));

        assertEquals(400, ex.getCode());
        verify(scheduleMapper, never()).rollbackRemainCount(anyLong(), anyInt());
    }

    @Test
    void cancelBooking_orderNotFound_throws404() {
        when(orderMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> bookingService.cancelBooking(999L, 100L, false, null));
        assertEquals(404, ex.getCode());
    }

    @Test
    void verifyByCode_validOrder_succeeds() {
        BookingOrder pending = new BookingOrder();
        pending.setId(88L);
        pending.setVerifyCode("ABCD1234");
        pending.setStatus(0);

        BookingOrder verified = new BookingOrder();
        verified.setId(88L);
        verified.setVerifyCode("ABCD1234");
        verified.setStatus(1);

        when(orderMapper.selectOne(any())).thenReturn(pending);
        when(orderMapper.verifyOrderAtomic(88L)).thenReturn(1);
        when(orderMapper.selectById(88L)).thenReturn(verified);

        BookingOrder res = bookingService.verifyByCode(" abcd1234 ");
        assertEquals(1, res.getStatus());
    }

    @Test
    void verifyByCode_alreadyUsedOrBlank_throwsBusinessException() {
        BusinessException blankEx = assertThrows(BusinessException.class,
                () -> bookingService.verifyByCode("   "));
        assertEquals(400, blankEx.getCode());

        BookingOrder used = new BookingOrder();
        used.setId(89L);
        used.setStatus(1);
        when(orderMapper.selectOne(any())).thenReturn(used);
        when(orderMapper.verifyOrderAtomic(89L)).thenReturn(0);

        BusinessException dupEx = assertThrows(BusinessException.class,
                () -> bookingService.verifyByCode("USED1234"));
        assertEquals(400, dupEx.getCode());
    }
}
