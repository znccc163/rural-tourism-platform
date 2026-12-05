package com.rural.tourism.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.rural.tourism.cache.InMemoryCacheService;
import com.rural.tourism.common.BusinessException;
import com.rural.tourism.dto.CreateBookingRequest;
import com.rural.tourism.entity.BookingOrder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class IdempotencyServiceTest {

    private IdempotencyService idempotencyService;
    private CreateBookingRequest req;

    @BeforeEach
    void setUp() {
        InMemoryCacheService cache = new InMemoryCacheService();
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        idempotencyService = new IdempotencyService(cache, mapper);

        req = new CreateBookingRequest();
        req.setScheduleId(1L);
        req.setVisitorCount(2);
        req.setContactName("张三");
        req.setContactPhone("13800138001");
    }

    @Test
    void executeBooking_withSameIdempotencyKey_replaysFirstOrderWithoutDuplicateExecution() {
        String key = idempotencyService.issueBookingToken(10L);
        AtomicInteger executions = new AtomicInteger(0);

        BookingOrder first = idempotencyService.executeBooking(10L, key, req, () -> {
            executions.incrementAndGet();
            BookingOrder o = new BookingOrder();
            o.setId(77L);
            o.setOrderNo("RT202612050001");
            return o;
        });

        BookingOrder second = idempotencyService.executeBooking(10L, key, req, () -> {
            executions.incrementAndGet();
            BookingOrder o = new BookingOrder();
            o.setId(78L);
            return o;
        });

        assertEquals(1, executions.get());
        assertEquals(77L, first.getId());
        assertEquals(77L, second.getId());
    }

    @Test
    void executeBooking_samePayloadWithoutKey_blocksRapidRepeat_andReleasesOnBusinessFailure() {
        AtomicInteger executions = new AtomicInteger(0);

        // 首次失败（如库存不足）应当释放指纹锁，允许立即重试
        assertThrows(BusinessException.class, () -> idempotencyService.executeBooking(10L, null, req, () -> {
            executions.incrementAndGet();
            throw new BusinessException(400, "名额不足");
        }));

        BookingOrder ok = idempotencyService.executeBooking(10L, null, req, () -> {
            executions.incrementAndGet();
            BookingOrder o = new BookingOrder();
            o.setId(88L);
            return o;
        });
        assertEquals(88L, ok.getId());
        assertEquals(2, executions.get());

        // 成功后短时间内相同参数再次提交应拦截
        BusinessException dup = assertThrows(BusinessException.class,
                () -> idempotencyService.executeBooking(10L, null, req, () -> new BookingOrder()));
        assertEquals(400, dup.getCode());
    }
}
