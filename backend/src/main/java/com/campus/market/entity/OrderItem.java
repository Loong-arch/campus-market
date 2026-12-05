package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campus.market.dto.OrderAppointmentVO;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单明细实体，对应 order_item 表
 * 一笔订单可包含多个商家的商品，按明细分别归属商家、分别结算
 */
@Data
@TableName("order_item")
public class OrderItem {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 订单ID */
    private Long orderId;

    /** 商家ID */
    private Long merchantId;

    /** 商品ID */
    private Long productId;

    /** 商品名称快照 */
    private String productName;

    /** 商品图片快照 */
    private String productImage;

    /** 成交单价 */
    private BigDecimal price;

    /** 数量 */
    private Integer quantity;

    /** 小计 */
    private BigDecimal subtotal;

    /** 0待发货,1已发货,2待收货,3已完成,4退款中,5已退款 */
    private Integer status;

    /** 商家发货时间（自动确认收货的时间基准之一） */
    private LocalDateTime shipTime;

    /** 发货备注 */
    private String shipRemark;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 商家店铺名称（非表字段，查询订单时批量补齐，供买家端展示） */
    @TableField(exist = false)
    private String shopName;

    /** 商家名称（非表字段，店铺名为空时用于拼“XXX店”兜底） */
    @TableField(exist = false)
    private String merchantName;

    /** 该明细是否已发表商品评价（非表字段，查询订单时批量补齐，供评价页展示） */
    @TableField(exist = false)
    private Boolean reviewed;

    /** 该商家当前交易约定（非表字段，查询订单时批量补齐） */
    @TableField(exist = false)
    private OrderAppointmentVO appointment;
}
