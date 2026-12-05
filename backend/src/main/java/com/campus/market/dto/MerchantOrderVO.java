package com.campus.market.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商家订单管理列表项
 * 商家是按订单明细维度看自己店铺的成交记录，因此这里把「明细 + 所属订单主表 + 买家」平铺到一个对象，
 * 避免前端只拿到 order_item 字段导致订单号、下单时间、实付金额、买家信息全是空的
 */
@Data
public class MerchantOrderVO {

    /** 订单明细ID */
    private Long id;

    /** 订单ID */
    private Long orderId;

    /** 商品ID */
    private Long productId;

    /** 商品名称快照 */
    private String productName;

    /** 商品图片（优先取明细快照，历史订单缺失时兜底取商品当前首图） */
    private String productImage;

    /** 成交单价 */
    private BigDecimal price;

    /** 数量 */
    private Integer quantity;

    /** 小计 */
    private BigDecimal subtotal;

    /** 明细状态：0待发货,1已发货,2待收货,3已完成,4退款中,5已退款 */
    private Integer status;

    /** 订单号 */
    private String orderNo;

    /** 商品总额 */
    private BigDecimal totalAmount;

    /** 积分抵扣金额 */
    private BigDecimal pointsDeduct;

    /** 实付金额 */
    private BigDecimal actualAmount;

    /** 订单状态：0待付款,1已付款,2已发货,3已完成,4已取消,5部分退款,6已退款 */
    private Integer orderStatus;

    /** 下单时间 */
    private LocalDateTime orderTime;

    /** 确认收货时间 */
    private LocalDateTime confirmTime;

    /** 买家用户ID */
    private Long userId;

    /** 买家登录账号 */
    private String buyerUsername;

    /** 买家姓名 */
    private String buyerName;

    /** 买家手机号 */
    private String buyerPhone;

    /** 买家好评率（商家对买家的星级折算） */
    private BigDecimal buyerGoodRate;

    /** 该明细是否已被商家评价（购买评价 type=1） */
    private Boolean buyerReviewed;

    /** 该明细是否已被商家评价（退货评价 type=2） */
    private Boolean returnReviewed;

    /** 商家发货时间 */
    private LocalDateTime shipTime;

    /** 发货备注 */
    private String shipRemark;

    /** 该订单在本店的交易约定 */
    private OrderAppointmentVO appointment;
}
