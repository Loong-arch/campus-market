package com.campus.market.controller;

import com.campus.market.common.Result;
import com.campus.market.service.BadgeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.Map;

/**
 * 导航红点计数接口
 * 一次请求返回当前角色所有模块的待处理数量，避免前端逐个模块调列表
 */
@RestController
@RequestMapping("/api/badge")
public class BadgeController {

    @Resource
    private BadgeService badgeService;

    /**
     * GET /api/badge/counts
     * 返回示例：{" /user/cart":2,"/user/orders":1,"/user/reviews":0}
     */
    @GetMapping("/counts")
    public Result<Map<String, Integer>> counts(@RequestAttribute("userId") Long userId,
                                               @RequestAttribute("role") String role) {
        return Result.success(badgeService.countByRole(role, userId));
    }
}
