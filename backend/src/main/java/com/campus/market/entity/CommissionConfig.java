package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 手续费与等级评估全局配置（单行表，id=1）
 */
@Data
@TableName("commission_config")
public class CommissionConfig {

    /** 固定为1 */
    @TableId("id")
    private Integer id;

    /** 统计窗口天数（默认90） */
    private Integer windowDays;

    /** 参与评估的最少已结算明细数（样本不足不出建议） */
    private Integer minOrders;

    /** 参与评估的最少评价条数（样本不足不出建议） */
    private Integer minReviews;

    /** 是否自动生效：0半自动(建议+管理员确认),1自动生效 */
    private Integer autoApply;

    /** 单次最多调整级数 */
    private Integer maxStep;

    /** 升级后降级保护天数 */
    private Integer downgradeProtectDays;

    /** 连续未达标次数达到该值才降级 */
    private Integer downgradeConfirmTimes;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
