package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 买家黑名单，对应 buyer_blacklist 表
 * 范围：1 商家级 / 2 平台级；状态：1 生效 / 0 已解除 / 2 已到期
 */
@Data
@TableName("buyer_blacklist")
public class BuyerBlacklist {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 范围:1商家级,2平台级 */
    private Integer scope;

    /** 商家ID（平台级为空） */
    private Long merchantId;

    /** 被拉黑买家ID */
    private Long userId;

    /** 拉黑原因 */
    private String reason;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间（空=永久） */
    private LocalDateTime endTime;

    /** 状态:1生效中,0已解除,2已到期 */
    private Integer status;

    /** 操作人类型:1商家,2管理员 */
    private Integer operatorType;

    /** 操作人ID */
    private Long operatorId;

    /** 操作人名称 */
    private String operatorName;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
