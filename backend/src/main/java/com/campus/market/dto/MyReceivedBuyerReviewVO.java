package com.campus.market.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户端「商家对我的评价」列表项
 */
@Data
public class MyReceivedBuyerReviewVO {

    /** 评价ID */
    private Long id;

    /** 商家ID */
    private Long merchantId;

    /** 店铺名称 */
    private String shopName;

    /** 商家名称 */
    private String merchantName;

    /** 订单ID */
    private Long orderId;

    /** 订单号 */
    private String orderNo;

    /** 商品ID */
    private Long productId;

    /** 商品名称 */
    private String productName;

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
