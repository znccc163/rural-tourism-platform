package com.rural.tourism.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rural.tourism.common.BusinessException;
import com.rural.tourism.dto.BatchScheduleRequest;
import com.rural.tourism.dto.ScheduleUpdateRequest;
import com.rural.tourism.entity.ScenicSchedule;
import com.rural.tourism.mapper.ScenicScheduleMapper;
import com.rural.tourism.mapper.ScenicSpotMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

@Service
public class ScheduleService {

    private final ScenicScheduleMapper scheduleMapper;
    private final ScenicSpotMapper spotMapper;

    public ScheduleService(ScenicScheduleMapper scheduleMapper, ScenicSpotMapper spotMapper) {
        this.scheduleMapper = scheduleMapper;
        this.spotMapper = spotMapper;
    }

    public List<ScenicSchedule> listSchedules(Long spotId, String startDate) {
        LocalDate from = (startDate != null && !startDate.trim().isEmpty())
                ? parseDate(startDate.trim())
                : LocalDate.now();
        return scheduleMapper.selectList(
                new LambdaQueryWrapper<ScenicSchedule>()
                        .eq(spotId != null, ScenicSchedule::getSpotId, spotId)
                        .ge(ScenicSchedule::getPlayDate, from)
                        .orderByAsc(ScenicSchedule::getPlayDate, ScenicSchedule::getId)
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public int batchCreate(BatchScheduleRequest req) {
        if (spotMapper.selectById(req.getSpotId()) == null) {
            throw new BusinessException(404, "目标景点不存在");
        }
        LocalDate start = parseDate(req.getStartDate().trim());
        String cleanSlot = req.getTimeSlot().trim();
        int created = 0;
        for (int i = 0; i < req.getDays(); i++) {
            LocalDate date = start.plusDays(i);
            Long exists = scheduleMapper.selectCount(
                    new LambdaQueryWrapper<ScenicSchedule>()
                            .eq(ScenicSchedule::getSpotId, req.getSpotId())
                            .eq(ScenicSchedule::getPlayDate, date)
                            .eq(ScenicSchedule::getTimeSlot, cleanSlot)
            );
            if (exists != null && exists > 0) {
                continue;
            }
            ScenicSchedule s = new ScenicSchedule();
            s.setSpotId(req.getSpotId());
            s.setPlayDate(date);
            s.setTimeSlot(cleanSlot);
            s.setTotalCount(req.getTotalCount());
            s.setRemainCount(req.getTotalCount());
            s.setStatus(1);
            scheduleMapper.insert(s);
            created++;
        }
        return created;
    }

    public void updateSchedule(Long id, ScheduleUpdateRequest req) {
        ScenicSchedule existing = scheduleMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "排班记录不存在");
        }
        ScenicSchedule update = new ScenicSchedule();
        update.setId(id);
        if (req.getStatus() != null) {
            update.setStatus(req.getStatus());
        }
        if (req.getTimeSlot() != null) {
            if (req.getTimeSlot().trim().isEmpty()) {
                throw new BusinessException(400, "时段描述不能为空");
            }
            update.setTimeSlot(req.getTimeSlot().trim());
        }
        if (req.getTotalCount() != null) {
            int oldTotal = existing.getTotalCount() != null ? existing.getTotalCount() : 0;
            int oldRemain = existing.getRemainCount() != null ? existing.getRemainCount() : 0;
            int booked = Math.max(0, oldTotal - oldRemain);
            if (req.getTotalCount() < booked) {
                throw new BusinessException(400, "接待上限不能低于已预约人数 (" + booked + ")");
            }
            update.setTotalCount(req.getTotalCount());
            update.setRemainCount(req.getTotalCount() - booked);
        }
        scheduleMapper.updateById(update);
    }

    private LocalDate parseDate(String text) {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException ex) {
            throw new BusinessException(400, "日期格式不正确，需为 yyyy-MM-dd");
        }
    }
}
