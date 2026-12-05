package com.campus.market.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 买家信用汇总（用户端展示商家对买家的好评率）
 */
@Data
public class BuyerReviewSummaryVO {

    /** 买家好评率（星级折算，保留2位） */
    private BigDecimal buyerGoodRate;

    /** 收到的评价条数 */
    private Integer reviewCount;

    /** 其中 4-5 星的条数 */
    private Integer goodCount;

    /** 样本是否较少（1-2 条） */
    private Boolean lowSample;
}
