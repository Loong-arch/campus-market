package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/**
 * 商家处罚请求
 * type=1 限时封禁需传 days；type=2 关店下架忽略 days
 */
@Data
public class PunishDTO {

    /** 处罚类型:1限时封禁,2关店下架 */
    @NotNull(message = "处罚类型不能为空")
    private Integer type;

    /** 封禁天数（1-365，仅限时封禁使用） */
    private Integer days;

    /** 处罚原因 */
    @Size(max = 200, message = "处罚原因不能超过200字")
    private String reason;
}
