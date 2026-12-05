package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 解除商家处罚请求
 */
@Data
public class RevokeDTO {

    /** 处罚类型:1限时封禁,2关店下架 */
    @NotNull(message = "处罚类型不能为空")
    private Integer type;
}
