package com.campus.market.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 店铺页商品评价（在商品评价基础上补充商品名，便于同店商品混排展示）
 */
@Data
public class ShopProductReviewVO {

    /** 评价ID */
    private Long id;

    /** 商品ID */
    private Long productId;

    /** 商品名称 */
    private String productName;

    /** 评价人ID */
    private Long userId;

    /** 评价人昵称（姓名为空时取账号） */
    private String userNickname;

    /** 评价人头像 */
    private String userAvatar;

    /** 星级 1-5 */
    private Integer rating;

    /** 评价内容 */
    private String content;

    /** 评价时间 */
    private LocalDateTime createTime;
}
