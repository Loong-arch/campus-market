package com.campus.market.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 商家端买家评价分组（按订单或按买家）
 */
@Data
public class BuyerReviewGroupVO {

    /** 分组键：订单ID或买家ID */
    private Long groupId;

    /** 订单ID（按订单分组时有值） */
    private Long orderId;

    /** 订单号（按订单分组时有值） */
    private String orderNo;

    /** 下单时间（按订单分组时有值） */
    private LocalDateTime orderTime;

    /** 买家用户ID */
    private Long userId;

    /** 买家昵称 */
    private String userNickname;

    /** 买家头像 */
    private String userAvatar;

    /** 买家好评率 */
    private BigDecimal buyerGoodRate;

    /** 本组评价条数 */
    private Integer reviewCount;

    /** 本组平均星级 */
    private BigDecimal avgRating;

    /** 本组涉及订单数（按买家分组时使用） */
    private Integer orderCount;

    /** 最近评价时间 */
    private LocalDateTime lastTime;

    /** 组内评价明细 */
    private List<BuyerReviewItemVO> items;
}
