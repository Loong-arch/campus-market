package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 轮播图启停请求
 */
@Data
public class BannerStatusDTO {

    /** 状态:1启用,0停用 */
    @NotNull(message = "状态不能为空")
    private Integer status;
}
