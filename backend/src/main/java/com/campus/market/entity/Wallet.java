package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户钱包实体，对应 wallet 表
 * 普通用户与商家共用，通过 ownerType + ownerId 区分归属
 */
@Data
@TableName("wallet")
public class Wallet {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 账户类型:0普通用户,1商家,2平台（平台钱包 ownerId 固定为 0） */
    private Integer ownerType;

    /** 账户ID（用户/商家ID；平台钱包固定为 0） */
    private Long ownerId;

    /** 余额（元） */
    private BigDecimal balance;

    /** 积分余额 */
    private Integer points;

    /** 乐观锁版本号 */
    @Version
    private Integer version;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
