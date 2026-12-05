package com.campus.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.market.entity.OrderAppointment;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 订单交易约定 Mapper
 */
public interface OrderAppointmentMapper extends BaseMapper<OrderAppointment> {

    /**
     * 商家待处理约定数（红点）：仅统计待发货/待收货订单下的「待商家确认」约定
     */
    @Select("SELECT COUNT(*) FROM order_appointment a JOIN orders o ON o.id = a.order_id " +
            "WHERE a.merchant_id = #{merchantId} AND a.status = 0 AND o.status IN (1, 2)")
    int countMerchantPending(@Param("merchantId") Long merchantId);
}
