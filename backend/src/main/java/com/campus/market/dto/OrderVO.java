package com.campus.market.dto;

import com.campus.market.entity.OrderItem;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单详情返回对象（订单基本信息 + 明细列表）
 */
@Data
public class OrderVO {

    /** 订单ID */
    private Long id;

    /** 订单号 */
    private String orderNo;

    /** 买家用户ID */
    private Long userId;

    /** 商品总额 */
    private BigDecimal totalAmount;

    /** 积分抵扣金额 */
    private BigDecimal pointsDeduct;

    /** 实付金额 */
    private BigDecimal actualAmount;

    /** 订单状态 */
    private Integer status;

    /** 下单时间 */
    private LocalDateTime orderTime;

    /** 确认收货时间（用于24小时退货窗口判断） */
    private LocalDateTime confirmTime;

    /** 订单明细列表（跨商家） */
    private List<OrderItem> items;
}
