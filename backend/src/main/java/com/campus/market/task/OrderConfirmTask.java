package com.campus.market.task;

import com.campus.market.mapper.OrderMapper;
import com.campus.market.service.OrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 订单定时任务：7天自动确认收货
 *
 * <p>业务规则：满足「全部商家已发货 + 全部约定已确认」且距
 * max(下单时间, 最晚发货时间, 最晚约定确认时间) 满7天的订单，系统自动确认收货，
 * 按商家等级计算手续费，将托管资金结算到商家钱包。</p>
 *
 * <p>未约定或未发齐的订单不会被扫描到，避免提前结算；上线前的存量在途订单
 * （无发货时间、无约定）仍按下单时间满7天自动确认。</p>
 *
 * <p>「避免重复执行」：状态筛选（确认后变为3）+ 托管账户仅结算 status=0 的明细，天然幂等。</p>
 */
@Slf4j
@Component
public class OrderConfirmTask {

    /** 自动确认天数：满足条件后7天 */
    private static final int AUTO_CONFIRM_DAYS = 7;

    @Resource
    private OrderMapper orderMapper;

    @Resource
    private OrderService orderService;

    /**
     * 每10分钟扫描一次，自动确认满足条件且已满7天的订单
     * cron 表达式：秒 分 时 日 月 周
     */
    @Scheduled(cron = "0 0/10 * * * ?")
    public void autoConfirmReceipt() {
        LocalDateTime deadline = LocalDateTime.now().minusDays(AUTO_CONFIRM_DAYS);

        // 新流程候选 + 存量在途候选，去重后逐单确认
        Set<Long> orderIds = new LinkedHashSet<>();
        orderIds.addAll(orderMapper.selectAutoConfirmNewIds(deadline));
        orderIds.addAll(orderMapper.selectAutoConfirmLegacyIds(deadline));

        if (orderIds.isEmpty()) {
            log.debug("本次扫描无满足自动确认条件的订单");
            return;
        }
        log.info("发现 {} 笔满足自动确认条件的订单，开始自动确认收货", orderIds.size());

        // 逐个确认收货：每笔订单独立事务，单笔失败不影响其他订单
        for (Long orderId : orderIds) {
            try {
                orderService.confirmReceipt(orderId);
                log.info("订单 [{}] 自动确认收货并结算成功", orderId);
            } catch (Exception e) {
                // 单笔失败仅记录日志，继续处理下一笔，避免整批中断
                log.error("订单 [{}] 自动确认收货失败，稍后重试", orderId, e);
            }
        }
    }

    /*
     * 【多实例部署说明】
     * 若后端部署多个实例，@Scheduled 会在每个实例独立触发，存在同一订单被多实例重复处理的风险。
     * 此时需引入分布式锁，例如：
     *   - Redis 分布式锁（Redisson / SET NX EX）：加锁成功后执行，锁超时自动释放；
     *   - 或使用 ShedLock（@SchedulerLock）保证同一时刻仅一个实例执行。
     * 单实例部署下，依靠上述「状态筛选 + 结算幂等」即可保证不重复。
     */
}
