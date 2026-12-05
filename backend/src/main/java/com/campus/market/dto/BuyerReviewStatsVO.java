package com.campus.market.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 商家端买家评价统计
 */
@Data
public class BuyerReviewStatsVO {

    /** 待评价的已完成购买明细数 */
    private Integer pendingPurchase;

    /** 待评价的已退款明细数 */
    private Integer pendingReturn;

    /** 已评价条数 */
    private Integer reviewedCount;

    /** 已评价的平均星级 */
    private BigDecimal avgRating;
}
