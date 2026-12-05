package com.campus.market.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端用户视图对象
 * 列表与详情共用：列表不填充钱包/统计字段，详情填充全部字段
 * 敏感信息（手机号、银行卡）在服务端脱敏，password 永不下发
 */
@Data
public class UserAdminVO {

    /** 用户ID */
    private Long id;

    /** 登录账号 */
    private String username;

    /** 姓名 */
    private String name;

    /** 手机号（脱敏） */
    private String phone;

    /** 邮箱 */
    private String email;

    /** 城市 */
    private String city;

    /** 性别:0未知,1男,2女 */
    private Integer gender;

    /** 注册状态:0待审核,1审核通过,2拒绝,3封禁 */
    private Integer status;

    /** 买家好评率(%) */
    private BigDecimal buyerGoodRate;

    /** 注册时间 */
    private LocalDateTime createTime;

    /** 银行卡号（脱敏，仅详情返回） */
    private String bankAccount;

    /** 钱包余额（仅详情） */
    private BigDecimal walletBalance;

    /** 积分余额（仅详情） */
    private Integer points;

    /** 订单数（仅详情） */
    private Long orderCount;

    /** 提交的评价数（商品评价 + 商家评价，仅详情） */
    private Long reviewCount;

    /** 是否被平台限制购买（仅详情） */
    private Boolean platformBlocked;
}
