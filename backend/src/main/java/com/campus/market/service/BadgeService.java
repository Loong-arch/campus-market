package com.campus.market.service;

import java.util.Map;

/**
 * 导航红点计数服务
 * 按当前角色返回各模块“待处理数量”，不落消息表、不维护已读状态
 */
public interface BadgeService {

    /**
     * 统计当前登录角色各导航模块的待处理数量
     * @param role   当前角色 user/merchant/admin
     * @param userId 当前登录主体ID（商家场景即商家ID）
     * @return key 为菜单路由路径，value 为待处理数量
     */
    Map<String, Integer> countByRole(String role, Long userId);
}
