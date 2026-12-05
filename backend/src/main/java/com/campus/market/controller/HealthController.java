package com.campus.market.controller;

import com.campus.market.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 健康检查接口（示例 Controller，用于验证项目启动与分层结构）
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    @GetMapping
    public Result<String> health() {
        return Result.success("校园二手交易市场系统后端运行正常");
    }
}
