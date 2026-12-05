package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 托管资金账户实体，对应 escrow_account 表
 * 下单后货款先进入托管账户，确认收货后扣手续费转给商家钱包
 */
@Data
@TableName("escrow_account")
public class EscrowAccount {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 订单明细ID（唯一） */
    private Long orderItemId;

    /** 订单ID */
    private Long orderId;

    /** 收款商家ID */
    private Long merchantId;

    /** 付款买家用户ID */
    private Long buyerId;

    /** 托管金额 */
    private BigDecimal amount;

    /** 结算费率快照 */
    private BigDecimal feeRate;

    /** 手续费金额 */
    private BigDecimal feeAmount;

    /** 结算给商家金额 */
    private BigDecimal settleAmount;

    /** 托管状态:0托管中,1已结算,2已退款 */
    private Integer status;

    /** 入托管时间 */
    private LocalDateTime createTime;

    /** 结算时间 */
    private LocalDateTime settleTime;
}
