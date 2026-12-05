package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 登录表单
 */
@Data
public class LoginDTO {

    /** 登录账号 */
    @NotBlank(message = "账号不能为空")
    private String username;

    /** 密码 */
    @NotBlank(message = "密码不能为空")
    private String password;

    /** 角色：user 普通用户 / merchant 商家 / admin 管理员 */
    @NotBlank(message = "角色不能为空")
    private String role;
}
