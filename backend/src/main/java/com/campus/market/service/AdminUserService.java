package com.campus.market.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.dto.UserAdminVO;
import com.campus.market.dto.UserUpdateDTO;

/**
 * 管理端用户服务
 * 覆盖：用户列表（脱敏）、详情、修改资料、注销（逻辑删除 + 匿名化）
 */
public interface AdminUserService {

    /** 分页查询用户，支持账号/姓名/手机号关键字与状态筛选 */
    IPage<UserAdminVO> pageUsers(String keyword, Integer status, Integer page, Integer size);

    /** 用户详情（含钱包余额、积分、订单数、评价数、平台拉黑状态） */
    UserAdminVO detail(Long userId);

    /** 修改用户资料（仅姓名/手机号/邮箱/城市/性别） */
    void updateProfile(Long userId, UserUpdateDTO dto);

    /** 注销用户：逻辑删除 + 匿名化，保留历史订单与评价 */
    void deleteUser(Long userId, Long operatorId, String reason);
}
