package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

/**
 * 加入购物车表单
 */
@Data
public class CartAddDTO {

    /** 商品ID */
    @NotNull(message = "商品不能为空")
    private Long productId;

    /** 数量 */
    @NotNull(message = "数量不能为空")
    @Min(value = 1, message = "数量至少为1")
    private Integer quantity;
}
