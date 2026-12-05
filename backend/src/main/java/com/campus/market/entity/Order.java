package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单实体，对应 orders 表
 */
@Data
@TableName("orders")
public class Order {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 订单号（唯一） */
    private String orderNo;

    /** 买家用户ID */
    private Long userId;

    /** 商品总额 */
    private BigDecimal totalAmount;

    /** 积分抵扣金额 */
    private BigDecimal pointsDeduct;

    /** 实付金额（总-抵扣） */
    private BigDecimal actualAmount;

    /** 0待付款,1已付款,2已发货,3已完成,4已取消,5部分退款,6已退款 */
    private Integer status;

    /** 下单时间（用于计算7天自动确认） */
    private LocalDateTime orderTime;

    /** 确认收货时间（用于24小时退货窗口） */
    private LocalDateTime confirmTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
