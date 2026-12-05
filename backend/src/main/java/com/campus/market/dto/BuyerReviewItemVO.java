package com.campus.market.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商家已提交的买家评价明细
 */
@Data
public class BuyerReviewItemVO {

    /** 评价ID */
    private Long id;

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

    /** 数量 */
    private Integer quantity;

    /** 明细状态 */
    private Integer itemStatus;

    /** 类型：1购买评价 2退货评价 */
    private Integer type;

    /** 星级 */
    private Integer rating;

    /** 内容 */
    private String content;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 修改时间 */
    private LocalDateTime updateTime;
}
