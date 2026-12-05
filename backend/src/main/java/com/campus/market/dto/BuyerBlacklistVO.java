package com.campus.market.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 黑名单记录展示对象（含买家基础信息）
 */
@Data
public class BuyerBlacklistVO {

    private Long id;

    /** 1商家级,2平台级 */
    private Integer scope;

    private Long merchantId;

    private Long userId;

    private String username;

    private String name;

    /** 买家好评率（全平台聚合，仅作参考） */
    private BigDecimal buyerGoodRate;

    private String reason;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private Integer status;

    private Integer operatorType;

    private String operatorName;

    private LocalDateTime createTime;
}
