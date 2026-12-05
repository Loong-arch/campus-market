package com.campus.market.task;

import com.campus.market.service.MerchantLevelService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * 商家等级月度评估任务
 * 每月 1 日 02:30 执行；默认半自动，只写建议，管理员在管理端确认后生效
 */
@Slf4j
@Component
public class MerchantLevelEvalTask {

    @Resource
    private MerchantLevelService merchantLevelService;

    @Scheduled(cron = "0 30 2 1 * ?")
    public void evaluateMonthly() {
        log.info("开始执行商家等级月度评估");
        int count = merchantLevelService.evaluateAll("system");
        log.info("商家等级月度评估完成，共评估 {} 家", count);
    }
}
