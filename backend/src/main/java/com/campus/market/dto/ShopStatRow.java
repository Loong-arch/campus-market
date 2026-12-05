package com.campus.market.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 店铺/商品聚合统计的通用行对象
 * 由于聚合 SQL 按场景返回不同列，未使用的字段保持 null，由 Service 合并。
 */
@Data
public class ShopStatRow {

    /** 商家ID（按商家聚合时有值） */
    private Long merchantId;

    /** 商品ID（按商品聚合时有值） */
    private Long productId;

    /** 在售商品数 */
    private Integer productCount;

    /** 在售商品总库存 */
    private Integer totalStock;

    /** 累计销量 */
    private Integer totalSales;

    /** 评价条数 */
    private Integer reviewCount;

    /** 平均星级 */
    private BigDecimal avgRating;

    /** 好评条数（>=4 星） */
    private Integer goodCount;
}
