package com.campus.market.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商家待评价买家列表项（购买明细或已退款明细）
 */
@Data
public class BuyerReviewPendingVO {

    /** 订单明细ID */
    private Long orderItemId;

    /** 订单ID */
    private Long orderId;

    /** 订单号 */
    private String orderNo;

    /** 下单时间 */
    private LocalDateTime orderTime;

    /** 买家用户ID */
    private Long userId;

    /** 买家昵称 */
    private String userNickname;

    /** 买家头像 */
    private String userAvatar;

    /** 买家好评率 */
    private BigDecimal buyerGoodRate;

    /** 商品ID */
    private Long productId;

    /** 商品名称 */
    private String productName;

    /** 商品图片 */
    private String productImage;

    /** 成交单价 */
    private BigDecimal price;

    /** 数量 */
    private Integer quantity;

    /** 小计 */
    private BigDecimal subtotal;

    /** 明细状态 */
    private Integer itemStatus;

    /** 待评价类型：1购买评价 2退货评价 */
    private Integer type;

    /** 退货申请ID（type=2 时有值） */
    private Long returnId;
}
