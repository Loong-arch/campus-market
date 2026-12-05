package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商家对买家评价实体，对应 buyer_review 表
 * 商家对买家发表评价，影响买家商家好评率
 */
@Data
@TableName("buyer_review")
public class BuyerReview {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 商家ID */
    private Long merchantId;

    /** 买家用户ID */
    private Long userId;

    /** 订单ID */
    private Long orderId;

    /** 订单明细ID（购买/退货评价的挂载对象，历史数据可能为空） */
    private Long orderItemId;

    /** 类型：1购买评价 2退货评价 */
    private Integer type;

    /** 文字评价 */
    private String content;

    /** 星级 1-5 */
    private Integer rating;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 修改时间 */
    private LocalDateTime updateTime;
}
