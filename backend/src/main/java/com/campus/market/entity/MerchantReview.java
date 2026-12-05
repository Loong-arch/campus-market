package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 买家对商家服务评价实体，对应 merchant_review 表
 * 买家对商家服务发表文字 + 五星评价
 */
@Data
@TableName("merchant_review")
public class MerchantReview {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 买家用户ID */
    private Long userId;

    /** 被评价商家ID */
    private Long merchantId;

    /** 订单ID */
    private Long orderId;

    /** 文字评价 */
    private String content;

    /** 星级 1-5 */
    private Integer rating;

    /** 创建时间 */
    private LocalDateTime createTime;
}
