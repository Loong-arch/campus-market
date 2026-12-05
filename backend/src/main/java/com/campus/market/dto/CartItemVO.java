package com.campus.market.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 购物车项返回对象（购物车项 + 商品摘要信息）
 */
@Data
public class CartItemVO {

    /** 购物车项ID */
    private Long cartItemId;

    /** 商品ID */
    private Long productId;

    /** 商品名称 */
    private String productName;

    /** 商品主图 */
    private String productImage;

    /** 成交单价 */
    private BigDecimal price;

    /** 数量 */
    private Integer quantity;

    /** 商品库存 */
    private Integer stock;

    /** 商家ID */
    private Long merchantId;

    /** 是否失效（商品已下架或店铺暂停营业） */
    private Boolean invalid;

    /** 失效原因 */
    private String invalidReason;
}
