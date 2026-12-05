package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMax;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * 用户自助充值请求（模拟支付）
 * 金额与限额由后端校验，不依赖前端
 */
@Data
public class WalletRechargeDTO {

    /** 客户端幂等号：每次充值生成一个，失败重试需复用，防止重复提交重复加钱 */
    @NotBlank(message = "充值请求号不能为空")
    @Size(max = 64, message = "充值请求号过长")
    @Pattern(regexp = "^[A-Za-z0-9-]{16,64}$", message = "充值请求号格式不正确")
    private String requestNo;

    /** 充值金额（元） */
    @NotNull(message = "充值金额不能为空")
    @DecimalMin(value = "0.01", message = "单笔充值不能少于 0.01 元")
    @DecimalMax(value = "5000.00", message = "单笔充值不能超过 5000 元")
    @Digits(integer = 8, fraction = 2, message = "充值金额最多保留两位小数")
    private BigDecimal amount;
}
