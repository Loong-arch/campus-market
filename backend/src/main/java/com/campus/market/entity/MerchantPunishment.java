package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商家处罚记录，对应 merchant_punishment 表
 * 类型：1限时封禁 / 2关店下架；状态：1生效中 / 0已解除 / 2已到期
 */
@Data
@TableName("merchant_punishment")
public class MerchantPunishment {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 商家ID */
    private Long merchantId;

    /** 处罚类型:1限时封禁,2关店下架 */
    private Integer type;

    /** 处罚原因 */
    private String reason;

    /** 处罚开始时间 */
    private LocalDateTime startTime;

    /** 处罚结束时间（封禁到期/提前解除时间，关店为空） */
    private LocalDateTime endTime;

    /** 状态:1生效中,0已解除,2已到期 */
    private Integer status;

    /** 操作管理员ID */
    private Long operatorId;

    /** 操作管理员名称 */
    private String operatorName;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
