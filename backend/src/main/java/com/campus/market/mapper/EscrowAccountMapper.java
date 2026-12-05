package com.campus.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.market.entity.EscrowAccount;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 托管资金账户 Mapper
 */
public interface EscrowAccountMapper extends BaseMapper<EscrowAccount> {

    /**
     * 原子结算托管账户：仅「托管中(0)」可更新为「已结算(1)」
     * WHERE status = 0 作为状态条件，抢到行锁并提交的请求才会更新成功，
     * 并发/重复确认收货时其余请求受影响行数为 0，从而避免重复打款
     * @return 受影响行数，0 表示已被其他请求结算
     */
    @Update("UPDATE escrow_account SET status = 1, fee_rate = #{feeRate}, fee_amount = #{feeAmount}, " +
            "settle_amount = #{settleAmount}, settle_time = #{settleTime} " +
            "WHERE id = #{id} AND status = 0")
    int settle(@Param("id") Long id,
               @Param("feeRate") BigDecimal feeRate,
               @Param("feeAmount") BigDecimal feeAmount,
               @Param("settleAmount") BigDecimal settleAmount,
               @Param("settleTime") LocalDateTime settleTime);

    /**
     * 平台手续费总额：已结算(1) 与已退款(2) 的手续费快照合计
     * 退款整单冲正会另写 type=5 负数流水，平台钱包余额才是净额
     */
    @Select("SELECT COALESCE(SUM(fee_amount), 0) AS totalFee, " +
            "COALESCE(SUM(CASE WHEN status = 1 THEN fee_amount ELSE 0 END), 0) AS settledFee, " +
            "COALESCE(SUM(CASE WHEN status = 2 THEN fee_amount ELSE 0 END), 0) AS refundedFee, " +
            "COUNT(*) AS orderCount " +
            "FROM escrow_account WHERE status IN (1, 2)")
    Map<String, Object> sumFeeTotals();

    /**
     * 按商家汇总手续费
     */
    @Select("SELECT e.merchant_id AS merchantId, m.shop_name AS shopName, " +
            "COUNT(*) AS orderCount, COALESCE(SUM(e.fee_amount), 0) AS feeAmount " +
            "FROM escrow_account e JOIN merchant m ON m.id = e.merchant_id " +
            "WHERE e.status IN (1, 2) GROUP BY e.merchant_id, m.shop_name " +
            "ORDER BY feeAmount DESC")
    List<Map<String, Object>> sumFeeByMerchant();

    /**
     * 按月汇总手续费（按结算时间）
     */
    @Select("SELECT DATE_FORMAT(settle_time, '%Y-%m') AS month, " +
            "COUNT(*) AS orderCount, COALESCE(SUM(fee_amount), 0) AS feeAmount " +
            "FROM escrow_account WHERE status IN (1, 2) AND settle_time IS NOT NULL " +
            "GROUP BY DATE_FORMAT(settle_time, '%Y-%m') ORDER BY month DESC")
    List<Map<String, Object>> sumFeeByMonth();

    /**
     * 商家窗口成交额与已结算明细数（status=1 已结算；已退款 status=2 不计入）
     */
    @Select("SELECT COALESCE(SUM(amount), 0) AS gmv, COUNT(*) AS orderCount " +
            "FROM escrow_account WHERE merchant_id = #{merchantId} AND status = 1 " +
            "AND settle_time >= #{since}")
    Map<String, Object> merchantGmv(@Param("merchantId") Long merchantId,
                                    @Param("since") LocalDateTime since);

    /**
     * 商家窗口已退款明细数（用于退货率）
     */
    @Select("SELECT COUNT(*) FROM escrow_account WHERE merchant_id = #{merchantId} " +
            "AND status = 2 AND settle_time >= #{since}")
    int merchantRefundCount(@Param("merchantId") Long merchantId,
                            @Param("since") LocalDateTime since);

    /**
     * 商家手续费明细（已结算/已退款），用于商家端展示
     */
    @Select("SELECT e.id, e.order_id AS orderId, o.order_no AS orderNo, o.status AS orderStatus, " +
            "oi.product_name AS productName, e.amount, e.fee_rate AS feeRate, " +
            "e.fee_amount AS feeAmount, e.settle_amount AS settleAmount, e.status, " +
            "e.settle_time AS settleTime " +
            "FROM escrow_account e " +
            "JOIN orders o ON o.id = e.order_id " +
            "JOIN order_item oi ON oi.id = e.order_item_id " +
            "WHERE e.merchant_id = #{merchantId} AND e.status IN (1, 2) " +
            "ORDER BY e.settle_time DESC, e.id DESC LIMIT 200")
    List<Map<String, Object>> merchantFeeRecords(@Param("merchantId") Long merchantId);
}
