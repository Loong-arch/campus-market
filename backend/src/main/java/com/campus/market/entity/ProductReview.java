package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商品评价实体，对应 product_review 表
 * 买家对已购买商品发表文字 + 五星评价
 */
@Data
@TableName("product_review")
public class ProductReview {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 商品ID */
    private Long productId;

    /** 订单明细ID（确保购买后可评） */
    private Long orderItemId;

    /** 买家用户ID */
    private Long userId;

    /** 文字评价 */
    private String content;

    /** 星级 1-5 */
    private Integer rating;

    /** 创建时间 */
    private LocalDateTime createTime;
}
