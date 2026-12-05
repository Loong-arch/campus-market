package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

/**
 * 商家等级调整表单（管理员操作）
 */
@Data
public class MerchantLevelDTO {

    /** 商家等级 1-5，对应交易费率 */
    @NotNull(message = "等级不能为空")
    @Min(value = 1, message = "等级最低1级")
    @Max(value = 5, message = "等级最高5级")
    private Integer level;
}
