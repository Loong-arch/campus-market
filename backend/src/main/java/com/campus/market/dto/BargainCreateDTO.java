package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * 买家发起议价报价的表单
 */
@Data
public class BargainCreateDTO {

    /** 商品ID */
    @NotNull(message = "商品ID不能为空")
    private Long productId;

    /** 买家出价，必须大于0且最多两位小数 */
    @NotNull(message = "出价不能为空")
    @DecimalMin(value = "0.01", message = "出价不能低于0.01元")
    @Digits(integer = 8, fraction = 2, message = "出价最多两位小数")
    private BigDecimal offerPrice;

    /** 买家留言（选填） */
    @Size(max = 200, message = "留言不能超过200字")
    private String buyerMessage;
}
