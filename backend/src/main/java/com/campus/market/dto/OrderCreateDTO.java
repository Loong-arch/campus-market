package com.campus.market.dto;

import lombok.Data;

/**
 * 一键下单表单
 */
@Data
public class OrderCreateDTO {

    /** 本次使用的积分数（100积分=1元），null 或 0 表示不使用积分 */
    private Integer usePoints;
}
