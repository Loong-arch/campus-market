package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 商家等级费率实体，对应 merchant_level 表
 * 等级越高费率越高：L1 0.10% / L2 0.20% / L3 0.50% / L4 0.75% / L5 1.00%
 * 门槛用于月度动态评估，全部满足才可升到该等级
 */
@Data
@TableName("merchant_level")
public class MerchantLevel {

    /** 商家等级1-5 */
    @TableId(value = "level")
    private Integer level;

    /** 交易手续费率 */
    private BigDecimal feeRate;

    /** 近90天最低成交额门槛 */
    private BigDecimal minGmv;

    /** 最低满意度门槛 */
    private BigDecimal minSatisfaction;

    /** 最低已结算明细数门槛 */
    private Integer minOrders;

    /** 最高退货率门槛(%) */
    private BigDecimal maxReturnRate;

    /** 备注/等级定位 */
    private String remark;
}
