package com.campus.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.market.entity.Order;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单 Mapper
 */
public interface OrderMapper extends BaseMapper<Order> {

    /**
     * 锁定订单行（当前读）：同一订单的多条退货并发审核时串行执行，
     * 避免各自基于旧的明细快照汇总出错误的退款状态
     */
    @Select("SELECT * FROM orders WHERE id = #{id} FOR UPDATE")
    Order selectForUpdate(@Param("id") Long id);

    /**
     * 退货审核后回写订单退款状态
     * 仅允许从「已完成(3)」或「部分退款(5)」迁移，且状态未变化时不重复迁移，
     * 并发审核同一订单的不同明细时，只有真正完成最后一次退款迁移的请求返回 1，
     * 从而保证整单退款终态(6)只写一次（手续费冲正依赖该返回值做幂等）
     *
     * @return 受影响行数，0 表示状态已被其他请求迁移
     */
    @Update("UPDATE orders SET status = #{status}, update_time = NOW() " +
            "WHERE id = #{id} AND status IN (3, 5) AND status <> #{status}")
    int updateRefundStatus(@Param("id") Long id, @Param("status") Integer status);

    /**
     * 新流程自动确认候选：已全部发货、每个商家约定均已确认，
     * 且 max(下单、最晚发货、最晚约定确认) 已满7天
     */
    @Select("SELECT o.id FROM orders o WHERE o.status = 2 " +
            "AND NOT EXISTS (SELECT 1 FROM order_item oi WHERE oi.order_id = o.id AND oi.status <> 2) " +
            "AND NOT EXISTS (SELECT 1 FROM order_item oi WHERE oi.order_id = o.id AND oi.ship_time IS NULL) " +
            "AND NOT EXISTS (SELECT 1 FROM order_item oi WHERE oi.order_id = o.id " +
            "  AND NOT EXISTS (SELECT 1 FROM order_appointment a WHERE a.order_id = o.id " +
            "    AND a.merchant_id = oi.merchant_id AND a.status = 2)) " +
            "AND GREATEST(o.order_time, " +
            "  COALESCE((SELECT MAX(oi.ship_time) FROM order_item oi WHERE oi.order_id = o.id), o.order_time), " +
            "  COALESCE((SELECT MAX(a.confirmed_time) FROM order_appointment a " +
            "    WHERE a.order_id = o.id AND a.status = 2), o.order_time)) <= #{deadline}")
    List<Long> selectAutoConfirmNewIds(@Param("deadline") LocalDateTime deadline);

    /**
     * 存量在途订单自动确认候选：无发货时间、无任何约定，仍按下单时间满7天
     */
    @Select("SELECT o.id FROM orders o WHERE o.status = 2 AND o.order_time <= #{deadline} " +
            "AND NOT EXISTS (SELECT 1 FROM order_item oi WHERE oi.order_id = o.id AND oi.ship_time IS NOT NULL) " +
            "AND NOT EXISTS (SELECT 1 FROM order_appointment a WHERE a.order_id = o.id)")
    List<Long> selectAutoConfirmLegacyIds(@Param("deadline") LocalDateTime deadline);
}
