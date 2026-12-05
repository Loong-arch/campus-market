package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 封禁/解封用户表单（管理员操作）
 */
@Data
public class BanDTO {

    /** true 封禁，false 解封 */
    @NotNull(message = "封禁状态不能为空")
    private Boolean banned;
}
