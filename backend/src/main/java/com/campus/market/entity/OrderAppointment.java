package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单交易约定实体，对应 order_appointment 表
 * 一笔订单可含多个商家，约定按 (order_id, merchant_id) 一店一约
 */
@Data
@TableName("order_appointment")
public class OrderAppointment {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 订单ID */
    private Long orderId;

    /** 商家ID */
    private Long merchantId;

    /** 买家ID */
    private Long userId;

    /** 约定交易时间 */
    private LocalDateTime meetTime;

    /** 约定交易地点 */
    private String meetPlace;

    /** 联系人（下单时买家资料快照） */
    private String contactName;

    /** 联系电话（下单时买家资料快照） */
    private String contactPhone;

    /** 发起方留言 */
    private String remark;

    /** 回应/拒绝原因 */
    private String reply;

    /** 发起方:1买家,2商家 */
    private Integer proposer;

    /** 0待商家确认,1待买家确认,2已确认,3已拒绝,4已取消,5已完成 */
    private Integer status;

    /** 改约总次数 */
    private Integer revisionCount;

    /** 买家改约次数 */
    private Integer buyerReviseCount;

    /** 商家改约次数 */
    private Integer merchantReviseCount;

    /** 确认时间 */
    private LocalDateTime confirmedTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
