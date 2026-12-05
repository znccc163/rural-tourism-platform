package com.rural.tourism.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rural.tourism.common.BusinessException;
import com.rural.tourism.dto.BannerNoticeSaveRequest;
import com.rural.tourism.entity.SysBannerNotice;
import com.rural.tourism.mapper.SysBannerNoticeMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class BannerNoticeService {

    private final SysBannerNoticeMapper bannerNoticeMapper;

    public BannerNoticeService(SysBannerNoticeMapper bannerNoticeMapper) {
        this.bannerNoticeMapper = bannerNoticeMapper;
    }

    public List<SysBannerNotice> listAll() {
        return bannerNoticeMapper.selectList(
                new LambdaQueryWrapper<SysBannerNotice>().orderByAsc(SysBannerNotice::getType, SysBannerNotice::getSortOrder)
        );
    }

    public SysBannerNotice create(BannerNoticeSaveRequest req) {
        validateBanner(req);
        SysBannerNotice item = new SysBannerNotice();
        applyFields(item, req);
        if (item.getStatus() == null) {
            item.setStatus(1);
        }
        if (item.getSortOrder() == null) {
            item.setSortOrder(0);
        }
        bannerNoticeMapper.insert(item);
        return item;
    }

    public void update(Long id, BannerNoticeSaveRequest req) {
        if (bannerNoticeMapper.selectById(id) == null) {
            throw new BusinessException(404, "轮播图或公告记录不存在");
        }
        validateBanner(req);
        SysBannerNotice item = new SysBannerNotice();
        item.setId(id);
        applyFields(item, req);
        bannerNoticeMapper.updateById(item);
    }

    public void delete(Long id) {
        if (bannerNoticeMapper.selectById(id) == null) {
            throw new BusinessException(404, "轮播图或公告记录不存在");
        }
        bannerNoticeMapper.deleteById(id);
    }

    private void validateBanner(BannerNoticeSaveRequest req) {
        if (req.getType() == 1 && (req.getImageUrl() == null || req.getImageUrl().trim().isEmpty())) {
            throw new BusinessException(400, "首页轮播图必须提供图片URL");
        }
    }

    private void applyFields(SysBannerNotice item, BannerNoticeSaveRequest req) {
        item.setType(req.getType());
        item.setTitle(req.getTitle().trim());
        item.setImageUrl(req.getImageUrl() != null ? req.getImageUrl().trim() : null);
        item.setContent(req.getContent());
        item.setSpotId(req.getSpotId());
        if (req.getSortOrder() != null) {
            item.setSortOrder(req.getSortOrder());
        }
        if (req.getStatus() != null) {
            item.setStatus(req.getStatus());
        }
    }
}
