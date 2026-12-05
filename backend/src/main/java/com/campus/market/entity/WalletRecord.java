package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 钱包收支流水实体，对应 wallet_record 表
 * 记录每一笔钱包金额变动
 */
@Data
@TableName("wallet_record")
public class WalletRecord {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 钱包ID */
    private Long walletId;

    /** 收支类型:1充值,2消费,3收入,4退款,5手续费 */
    private Integer type;

    /** 变动金额（正入负出） */
    private BigDecimal amount;

    /** 变动后余额 */
    private BigDecimal balanceAfter;

    /** 关联订单ID */
    private Long orderId;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;
}
