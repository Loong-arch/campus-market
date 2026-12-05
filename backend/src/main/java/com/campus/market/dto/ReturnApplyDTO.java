package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 退货申请表单
 */
@Data
public class ReturnApplyDTO {

    /** 订单明细ID */
    @NotNull(message = "订单明细不能为空")
    private Long orderItemId;

    /** 退货原因 */
    @NotBlank(message = "退货原因不能为空")
    private String reason;
}
