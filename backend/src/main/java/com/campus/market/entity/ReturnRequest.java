package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 退货申请实体，对应 return_request 表
 */
@Data
@TableName("return_request")
public class ReturnRequest {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 订单ID */
    private Long orderId;

    /** 订单明细ID */
    private Long orderItemId;

    /** 买家用户ID */
    private Long userId;

    /** 商家ID */
    private Long merchantId;

    /** 退货原因 */
    private String reason;

    /** 0待审核,1已通过,2已拒绝,3已完成,4已取消 */
    private Integer status;

    /** 退货发起时间（校验是否超收货24小时） */
    private LocalDateTime applyTime;

    /** 审核时间 */
    private LocalDateTime auditTime;

    /** 审核人（商家）ID */
    private Long auditBy;

    /** 审核备注 */
    private String auditRemark;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
