package com.campus.market.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 交易约定视图对象
 * 买家端与商家端共用：买家端额外返回商家店铺信息与联系电话（仅确认后）
 */
@Data
public class OrderAppointmentVO {

    /** 约定ID */
    private Long id;

    /** 订单ID */
    private Long orderId;

    /** 商家ID */
    private Long merchantId;

    /** 商家店铺名 */
    private String merchantShopName;

    /** 商家名称 */
    private String merchantName;

    /** 商家联系电话（仅买家端且约定已确认时返回） */
    private String merchantPhone;

    /** 商家当前是否不可交易（关店或封禁） */
    private Boolean merchantUnavailable;

    /** 约定交易时间 */
    private LocalDateTime meetTime;

    /** 约定交易地点 */
    private String meetPlace;

    /** 联系人 */
    private String contactName;

    /** 联系电话 */
    private String contactPhone;

    /** 留言 */
    private String remark;

    /** 回应/拒绝原因 */
    private String reply;

    /** 发起方:1买家,2商家 */
    private Integer proposer;

    /** 0待商家确认,1待买家确认,2已确认,3已拒绝,4已取消,5已完成 */
    private Integer status;

    /** 改约总次数 */
    private Integer revisionCount;

    /** 确认时间 */
    private LocalDateTime confirmedTime;

    /** 创建时间 */
    private LocalDateTime createTime;
}
