package com.rural.tourism.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.rural.tourism.common.BusinessException;
import com.rural.tourism.entity.SysUser;
import com.rural.tourism.mapper.SysUserMapper;
import org.springframework.stereotype.Service;

@Service
public class UserManageService {

    private final SysUserMapper userMapper;

    public UserManageService(SysUserMapper userMapper) {
        this.userMapper = userMapper;
    }

    public Page<SysUser> adminPageUsers(int page, int size) {
        return userMapper.selectPage(
                new Page<>(Math.max(1, page), Math.min(Math.max(1, size), 100)),
                new LambdaQueryWrapper<SysUser>().orderByDesc(SysUser::getId)
        );
    }

    public void updateUserStatus(Long targetUserId, Long currentAdminId, Integer status) {
        if (targetUserId.equals(currentAdminId)) {
            throw new BusinessException(400, "不能修改当前登录管理员自身的状态");
        }
        if (userMapper.selectById(targetUserId) == null) {
            throw new BusinessException(404, "目标用户不存在");
        }
        SysUser user = new SysUser();
        user.setId(targetUserId);
        user.setStatus(status);
        userMapper.updateById(user);
    }
}
