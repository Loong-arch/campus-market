package com.campus.market.dto;

import lombok.Data;

import java.util.List;

/**
 * 买家当前购买限制状态（购物车失效标记等使用）
 */
@Data
public class BuyerBlockStatusVO {

    /** 是否被平台级拉黑 */
    private Boolean platformBlocked;

    /** 被哪些商家拉黑（商家ID集合） */
    private List<Long> blockedMerchantIds;
}
