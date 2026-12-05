package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * 钱包充值请求（管理员操作）
 */
@Data
public class RechargeDTO {

    /** 目标用户ID */
    @NotNull(message = "用户不能为空")
    private Long userId;

    /** 充值金额 */
    @NotNull(message = "金额不能为空")
    private BigDecimal amount;
}
