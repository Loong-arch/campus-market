package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商家实体，对应 merchant 表
 */
@Data
@TableName("merchant")
public class Merchant {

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

    /** 性别:0未知,1男,2女 */
    private Integer gender;

    /** 银行账号（16位数字） */
    private String bankAccount;

    /** 店铺名称 */
    private String shopName;

    /** 营业执照图片URL */
    private String businessLicenseUrl;

    /** 身份证图片URL */
    private String idCardUrl;

    /** 商家等级1-5 */
    private Integer level;

    /** 等级来源:0手动,1自动 */
    private Integer levelSource;

    /** 最近一次等级变更时间（用于升级后降级保护） */
    private LocalDateTime levelUpdateTime;

    /** 人工调整后的等级保护截止时间（保护期内不自动评估） */
    private LocalDateTime levelLockUntil;

    /** 连续未达标次数（连续2次才降级） */
    private Integer levelFailStreak;

    /** 注册状态:0待审核,1审核通过,2拒绝,3封禁 */
    private Integer status;

    /** 限时封禁截止时间（读取时判断，空表示未封禁） */
    private LocalDateTime banUntil;

    /** 店铺关停:0正常,1暂停营业（前台不可见，仅可处理订单与退货） */
    private Integer shopClosed;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除:0否,1是 */
    private Integer deleted;
}
