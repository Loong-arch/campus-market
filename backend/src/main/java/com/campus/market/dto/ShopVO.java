package com.campus.market.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 店铺展示对象（首页店铺列表、店铺页头部使用）
 * 所有指标均由现有表实时聚合：在售商品数/库存/销量来自 product，
 * 店铺评分/好评率来自 merchant_review，商品评价数来自 product_review。
 */
@Data
public class ShopVO {

    /** 商家ID（展示为 M 编号） */
    private Long id;

    /** 店铺名 */
    private String shopName;

    /** 商家名称（店铺名缺失时兜底拼“XXX店”） */
    private String merchantName;

    /** 商家等级 1-5 */
    private Integer level;

    /** 在售商品数（status=2） */
    private Integer productCount;

    /** 在售商品总库存 */
    private Integer totalStock;

    /** 累计销量（在售商品 sales_count 合计） */
    private Integer totalSales;

    /** 商品评价条数 */
    private Integer productReviewCount;

    /** 店铺评分（merchant_review 平均星级，无评价为 null） */
    private BigDecimal rating;

    /** 店铺评价条数 */
    private Integer reviewCount;

    /** 店铺好评率（merchant_review 中 >=4 星占比，无评价为 null） */
    private BigDecimal goodRate;

    /** 开店时间 */
    private LocalDateTime createTime;

    /** 店铺关停:0正常,1暂停营业（前台展示暂停营业，商品与评价不可见） */
    private Integer closed;
}
