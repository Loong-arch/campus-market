package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 积分记录实体，对应 points_record 表
 * 记录积分获取与积分抵扣消耗
 */
@Data
@TableName("points_record")
public class PointsRecord {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 钱包ID */
    private Long walletId;

    /** 积分类型:1获取,2抵扣 */
    private Integer type;

    /** 变动积分（正获取负抵扣） */
    private Integer points;

    /** 变动后积分 */
    private Integer pointsAfter;

    /** 关联订单ID */
    private Long orderId;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;
}
