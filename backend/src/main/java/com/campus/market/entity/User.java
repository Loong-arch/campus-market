package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 普通用户实体，对应 user 表
 */
@Data
@TableName("user")
public class User {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 登录账号 */
    private String username;

    /** 密码（BCrypt加密） */
    private String password;

    /** 姓名 */
    private String name;

    /** 手机号 */
    private String phone;

    /** 邮箱 */
    private String email;

    /** 城市 */
    private String city;

    /** 性别:0未知,1男,2女 */
    private Integer gender;

    /** 银行账号（16位数字） */
    private String bankAccount;

    /** 注册状态:0待审核,1审核通过,2拒绝,3封禁 */
    private Integer status;

    /** 封禁前的注册状态（解封时恢复，未封禁时为空） */
    private Integer statusBeforeBan;

    /** 头像URL */
    private String avatar;

    /** 买家商家好评率(%) */
    private BigDecimal buyerGoodRate;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除:0否,1是 */
    private Integer deleted;

    /** 注销时间 */
    private LocalDateTime deleteTime;

    /** 注销操作人（管理员ID） */
    private Long deleteOperator;

    /** 注销原因 */
    private String deleteReason;
}
