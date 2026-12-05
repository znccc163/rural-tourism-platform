package com.rural.tourism.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.rural.tourism.common.BusinessException;
import com.rural.tourism.dto.CategorySaveRequest;
import com.rural.tourism.entity.ScenicCategory;
import com.rural.tourism.entity.ScenicSpot;
import com.rural.tourism.mapper.ScenicCategoryMapper;
import com.rural.tourism.mapper.ScenicSpotMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CategoryService {

    private final ScenicCategoryMapper categoryMapper;
    private final ScenicSpotMapper spotMapper;
    private final RecommendationService recommendationService;

    public CategoryService(ScenicCategoryMapper categoryMapper,
                           ScenicSpotMapper spotMapper,
                           RecommendationService recommendationService) {
        this.categoryMapper = categoryMapper;
        this.spotMapper = spotMapper;
        this.recommendationService = recommendationService;
    }

    public List<ScenicCategory> listAll() {
        return categoryMapper.selectList(
                new LambdaQueryWrapper<ScenicCategory>().orderByAsc(ScenicCategory::getSortOrder)
        );
    }

    public ScenicCategory create(CategorySaveRequest req) {
        String cleanName = req.getName().trim();
        Long dup = categoryMapper.selectCount(
                new LambdaQueryWrapper<ScenicCategory>().eq(ScenicCategory::getName, cleanName)
        );
        if (dup != null && dup > 0) {
            throw new BusinessException(400, "分类名称已存在");
        }
        ScenicCategory cat = new ScenicCategory();
        cat.setName(cleanName);
        cat.setIcon(req.getIcon());
        cat.setSortOrder(req.getSortOrder() != null ? req.getSortOrder() : 0);
        cat.setStatus(req.getStatus() != null ? req.getStatus() : 1);
        categoryMapper.insert(cat);
        recommendationService.evictAllCache();
        return cat;
    }

    public void update(Long id, CategorySaveRequest req) {
        if (categoryMapper.selectById(id) == null) {
            throw new BusinessException(404, "景点分类不存在");
        }
        ScenicCategory cat = new ScenicCategory();
        cat.setId(id);
        cat.setName(req.getName().trim());
        if (req.getIcon() != null) {
            cat.setIcon(req.getIcon());
        }
        if (req.getSortOrder() != null) {
            cat.setSortOrder(req.getSortOrder());
        }
        if (req.getStatus() != null) {
            cat.setStatus(req.getStatus());
        }
        categoryMapper.updateById(cat);
        recommendationService.evictAllCache();
    }

    public void delete(Long id) {
        if (categoryMapper.selectById(id) == null) {
            throw new BusinessException(404, "景点分类不存在");
        }
        Long cnt = spotMapper.selectCount(new LambdaQueryWrapper<ScenicSpot>().eq(ScenicSpot::getCategoryId, id));
        if (cnt != null && cnt > 0) {
            throw new BusinessException(400, "该分类下仍有关联景点，无法直接删除");
        }
        categoryMapper.deleteById(id);
        recommendationService.evictAllCache();
    }
}
