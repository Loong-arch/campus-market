package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品实体，对应 product 表
 */
@Data
@TableName("product")
public class Product {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 商家ID */
    private Long merchantId;

    /** 商品名称 */
    private String name;

    /** 商品类别 */
    private String category;

    /** 原价 */
    private BigDecimal originalPrice;

    /** 折扣价（成交价） */
    private BigDecimal discountPrice;

    /** 尺寸 */
    private String size;

    /** 使用说明 */
    private String description;

    /** 是否允许议价:0否,1是 */
    private Integer allowBargain;

    /** 商品数量/库存 */
    private Integer stock;

    /** 新旧程度:1全新,2九成新,3八成新,4七成新,5六成新及以下 */
    private Integer conditionLevel;

    /** 状态:0创建,1待审核,2已发布,3锁定,4已售出,5已下架 */
    private Integer status;

    /** 历史销量 */
    private Integer salesCount;

    /** 好评率(%) */
    private BigDecimal goodRate;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除:0否,1是 */
    private Integer deleted;
}
