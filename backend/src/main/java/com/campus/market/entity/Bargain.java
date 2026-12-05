package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品议价报价实体，对应 bargain 表
 */
@Data
@TableName("bargain")
public class Bargain {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 商品ID */
    private Long productId;

    /** 商家ID（冗余，便于商家端查询） */
    private Long merchantId;

    /** 买家用户ID */
    private Long buyerId;

    /** 议价基准价（出价时商品折扣价快照） */
    private BigDecimal originalPrice;

    /** 买家出价 */
    private BigDecimal offerPrice;

    /** 商家接受后的成交价（=出价） */
    private BigDecimal agreedPrice;

    /** 状态:0待回应,1已接受,2已拒绝,3已过期,4已下单 */
    private Integer status;

    /** 买家留言 */
    private String buyerMessage;

    /** 商家回应备注（拒绝原因等） */
    private String replyMessage;

    /** 成交后生成的订单ID（防重复下单） */
    private Long orderId;

    /** 过期时间（待回应3天/已接受24小时） */
    private LocalDateTime expireTime;

    /** 商家回应时间 */
    private LocalDateTime replyTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除:0否,1是 */
    private Integer deleted;
}
