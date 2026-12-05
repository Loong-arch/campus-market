package com.campus.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.market.entity.OrderItem;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 订单明细 Mapper
 */
public interface OrderItemMapper extends BaseMapper<OrderItem> {

    /**
     * 买家待评价数量：已完成且尚未写过商品评价的明细
     */
    @Select("SELECT COUNT(*) FROM order_item oi JOIN orders o ON oi.order_id = o.id " +
            "WHERE o.user_id = #{userId} AND oi.status = 3 " +
            "AND NOT EXISTS (SELECT 1 FROM product_review pr WHERE pr.order_item_id = oi.id)")
    Integer countPendingReview(@Param("userId") Long userId);

    /**
     * 商家待处理数量：待发货(0) + 待收货(2) 明细（买家确认收货后自动减少）
     */
    @Select("SELECT COUNT(*) FROM order_item WHERE merchant_id = #{merchantId} AND status IN (0, 2)")
    Integer countMerchantPendingReceive(@Param("merchantId") Long merchantId);
}
