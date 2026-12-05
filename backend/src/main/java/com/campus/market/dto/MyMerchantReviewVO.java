package com.campus.market.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 我的商家评价展示对象（买家查看自己对商家的服务评价）
 */
@Data
public class MyMerchantReviewVO {

    /** 评价ID */
    private Long id;

    /** 商家ID */
    private Long merchantId;

    /** 商家店铺名称 */
    private String shopName;

    /** 商家名称（店铺名为空时前端兜底拼“XXX店”） */
    private String merchantName;

    /** 关联订单ID */
    private Long orderId;

    /** 关联订单号（展示“哪一次下单”用） */
    private String orderNo;

    /** 星级 1-5 */
    private Integer rating;

    /** 评价内容（空值已兜底为空串） */
    private String content;

    /** 评价时间 */
    private LocalDateTime createTime;
}
