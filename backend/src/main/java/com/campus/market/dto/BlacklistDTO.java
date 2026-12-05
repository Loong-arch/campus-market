package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.Size;

/**
 * 拉黑买家请求
 * days 为空表示永久
 */
@Data
public class BlacklistDTO {

    /** 被拉黑买家ID（商家端使用；管理端取路径参数） */
    private Long userId;

    /** 拉黑原因 */
    @Size(max = 255, message = "拉黑原因不能超过255字")
    private String reason;

    /** 拉黑天数：空=永久，商家可选30/90 */
    private Integer days;
}
