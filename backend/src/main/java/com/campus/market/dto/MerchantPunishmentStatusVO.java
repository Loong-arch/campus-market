package com.campus.market.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商家当前处罚状态（商家端顶部提示 / 工作台展示）
 */
@Data
public class MerchantPunishmentStatusVO {

    /** 是否处于限时封禁期 */
    private Boolean banned;

    /** 封禁截止时间 */
    private LocalDateTime banUntil;

    /** 封禁原因 */
    private String banReason;

    /** 店铺是否暂停营业 */
    private Boolean shopClosed;

    /** 关店原因 */
    private String closeReason;
}
