package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 模拟充值订单实体，对应 recharge_order 表
 * 每次用户自助充值先落一条记录，(userId, requestNo) 唯一索引用于幂等防重复提交
 */
@Data
@TableName("recharge_order")
public class RechargeOrder {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 客户端幂等号（每次充值请求唯一，重试需复用） */
    private String requestNo;

    /** 充值用户ID */
    private Long userId;

    /** 充值金额（元） */
    private BigDecimal amount;

    /** 创建时间 */
    private LocalDateTime createTime;
}
