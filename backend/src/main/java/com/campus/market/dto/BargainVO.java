package com.campus.market.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 议价报价展示对象（买家"我的议价"与商家"议价处理"共用）
 */
@Data
public class BargainVO {

    /** 报价ID */
    private Long id;

    /** 商品ID */
    private Long productId;

    /** 商品名称 */
    private String productName;

    /** 商品封面图 */
    private String productImage;

    /** 商家ID */
    private Long merchantId;

    /** 商家店铺名称 */
    private String shopName;

    /** 商家名称 */
    private String merchantName;

    /** 买家用户ID */
    private Long buyerId;

    /** 买家昵称 */
    private String buyerNickname;

    /** 议价基准价（出价时商品售价快照） */
    private BigDecimal originalPrice;

    /** 买家出价 */
    private BigDecimal offerPrice;

    /** 成交价（商家接受后才有值） */
    private BigDecimal agreedPrice;

    /** 状态:0待回应,1已接受,2已拒绝,3已过期,4已下单 */
    private Integer status;

    /** 买家留言 */
    private String buyerMessage;

    /** 商家回应备注 */
    private String replyMessage;

    /** 成交订单ID */
    private Long orderId;

    /** 提交时间 */
    private LocalDateTime createTime;

    /** 商家回应时间 */
    private LocalDateTime replyTime;

    /** 过期时间 */
    private LocalDateTime expireTime;
}
