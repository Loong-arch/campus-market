package com.campus.market.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商品评价展示对象（商品详情页公开使用）
 */
@Data
public class ProductReviewVO {

    /** 评价ID */
    private Long id;

    /** 评价人ID */
    private Long userId;

    /** 评价人昵称（姓名为空时取账号） */
    private String userNickname;

    /** 评价人头像 */
    private String userAvatar;

    /** 星级 1-5 */
    private Integer rating;

    /** 评价内容（空值已兜底为空串） */
    private String content;

    /** 评价时间 */
    private LocalDateTime createTime;
}
