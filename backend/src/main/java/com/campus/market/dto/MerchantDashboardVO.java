package com.campus.market.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 商家店铺工作台数据（商家端首页）
 * 以自己店铺为维度汇总经营情况：商品库存/销量/评价与两类买家评价。
 */
@Data
public class MerchantDashboardVO {

    /** 店铺基础信息与在售指标 */
    private ShopVO shop;

    /** 当前等级费率（来自 merchant_level） */
    private BigDecimal feeRate;

    /** 待审核商品数（status=1） */
    private Integer pendingCount;

    /** 已下架商品数（status=5） */
    private Integer offShelfCount;

    /** 商品评价平均星级 */
    private BigDecimal productAvgRating;

    /** 店铺评价平均星级 */
    private BigDecimal shopAvgRating;

    /** 全部商品（含待审核/已下架），带库存、历史销量与评价指标 */
    private List<ProductStat> products;

    /** 最近商品评价（含商品名） */
    private List<ShopProductReviewVO> productReviews;

    /** 最近店铺评价（买家对我的服务评价） */
    private List<ProductReviewVO> shopReviews;

    /** 单个商品的经营指标 */
    @Data
    public static class ProductStat {

        /** 商品ID */
        private Long id;

        /** 商品名称 */
        private String name;

        /** 封面图 */
        private String coverImage;

        /** 当前售价 */
        private BigDecimal price;

        /** 库存 */
        private Integer stock;

        /** 历史销量 */
        private Integer salesCount;

        /** 商品状态：0创建,1待审核,2已发布,5已下架 */
        private Integer status;

        /** 评价条数 */
        private Integer reviewCount;

        /** 平均星级 */
        private BigDecimal avgRating;

        /** 好评率（>=4 星占比） */
        private BigDecimal goodRate;

        /** 创建时间 */
        private LocalDateTime createTime;
    }
}
