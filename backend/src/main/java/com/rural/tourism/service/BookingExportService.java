package com.rural.tourism.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rural.tourism.entity.BookingOrder;
import com.rural.tourism.entity.ScenicSpot;
import com.rural.tourism.mapper.BookingOrderMapper;
import com.rural.tourism.mapper.ScenicSpotMapper;
import org.springframework.stereotype.Service;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class BookingExportService {

    private static final String[] STATUS_LABELS = {"待核销", "已完成", "已取消", "已过期"};

    private final BookingOrderMapper orderMapper;
    private final ScenicSpotMapper spotMapper;

    public BookingExportService(BookingOrderMapper orderMapper, ScenicSpotMapper spotMapper) {
        this.orderMapper = orderMapper;
        this.spotMapper = spotMapper;
    }

    public void exportCsv(Integer status, HttpServletResponse response) throws IOException {
        List<BookingOrder> orders = orderMapper.selectList(
                new LambdaQueryWrapper<BookingOrder>()
                        .eq(status != null, BookingOrder::getStatus, status)
                        .orderByDesc(BookingOrder::getCreateTime)
        );
        Map<Long, String> spotNames = spotMapper.selectList(null).stream()
                .collect(Collectors.toMap(ScenicSpot::getId, ScenicSpot::getName, (a, b) -> a));

        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=rural_bookings_export.csv");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());

        PrintWriter writer = response.getWriter();
        writer.write('\uFEFF'); // UTF-8 BOM，避免 Excel 打开中文乱码
        writer.println("预约单号,核销码,景点名称,游玩日期,预约时段,预约人数,预计费用(元),联系人,手机号,订单状态,下单时间,核销时间");

        for (BookingOrder o : orders) {
            String st = (o.getStatus() != null && o.getStatus() >= 0 && o.getStatus() < STATUS_LABELS.length)
                    ? STATUS_LABELS[o.getStatus()] : "未知";
            String spotName = spotNames.getOrDefault(o.getSpotId(), "景点#" + o.getSpotId());
            writer.printf("%s,%s,%s,%s,%s,%d,%s,%s,%s,%s,%s,%s%n",
                    csvSafe(o.getOrderNo()),
                    csvSafe(o.getVerifyCode()),
                    csvSafe(spotName),
                    o.getPlayDate() != null ? o.getPlayDate() : "",
                    csvSafe(o.getTimeSlot()),
                    o.getVisitorCount() != null ? o.getVisitorCount() : 0,
                    o.getTotalAmount() != null ? o.getTotalAmount() : "0.00",
                    csvSafe(o.getContactName()),
                    csvSafe(o.getContactPhone()),
                    st,
                    o.getCreateTime() != null ? o.getCreateTime() : "",
                    o.getVerifyTime() != null ? o.getVerifyTime() : ""
            );
        }
        writer.flush();
    }

    /**
     * CSV 转义与公式注入防护（防止 =/+/-/@ 前缀在 Excel 中触发公式执行）
     */
    public String csvSafe(String val) {
        if (val == null) {
            return "";
        }
        String sanitized = val;
        if (!sanitized.isEmpty()) {
            char first = sanitized.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                sanitized = "'" + sanitized;
            }
        }
        return "\"" + sanitized.replace("\"", "\"\"") + "\"";
    }
}
