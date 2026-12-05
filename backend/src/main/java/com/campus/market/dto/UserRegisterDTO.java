package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/**
 * 普通用户注册表单
 */
@Data
public class UserRegisterDTO {

    /** 登录账号 */
    @NotBlank(message = "账号不能为空")
    @Size(min = 3, max = 50, message = "账号长度需在3-50之间")
    private String username;

    /** 密码 */
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 50, message = "密码长度需在6-50之间")
    private String password;

    /** 姓名 */
    @NotBlank(message = "姓名不能为空")
    private String name;

    /** 手机号 */
    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    /** 邮箱 */
    private String email;

    /** 城市 */
    private String city;

    /** 性别:0未知,1男,2女 */
    private Integer gender;

    /** 银行账号（16位数字） */
    @Pattern(regexp = "^\\d{16}$", message = "银行账号需为16位数字")
    private String bankAccount;

    /** 图片验证码 */
    @NotBlank(message = "验证码不能为空")
    private String captchaCode;
}
