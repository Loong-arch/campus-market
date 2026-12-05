package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商家等级评估记录实体，对应 merchant_level_eval 表
 * 半自动模式：评估只写建议(status=0)，管理员确认后才修改商家等级
 */
@Data
@TableName("merchant_level_eval")
public class MerchantLevelEval {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 商家ID */
    private Long merchantId;

    /** 评估时等级 */
    private Integer oldLevel;

    /** 建议等级 */
    private Integer suggestLevel;

    /** 最终生效等级（待确认时为空） */
    private Integer finalLevel;

    /** 满意度快照 */
    private BigDecimal satisfaction;

    /** 窗口成交额快照 */
    private BigDecimal gmv;

    /** 窗口已结算明细数 */
    private Integer orderCount;

    /** 窗口评价条数 */
    private Integer reviewCount;

    /** 退货率(%) */
    private BigDecimal returnRate;

    /** 结论/原因 */
    private String reason;

    /** 状态:0待确认,1已生效,2已忽略/无需处理 */
    private Integer status;

    /** 评估时间 */
    private LocalDateTime evalTime;

    /** 处理时间 */
    private LocalDateTime handleTime;

    /** 处理人（A+管理员ID / system） */
    private String handler;
}
