package com.campus.market.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.dto.MerchantOrderVO;
import com.campus.market.dto.OrderVO;
import com.campus.market.entity.Order;
import com.campus.market.entity.OrderItem;
import com.campus.market.entity.ReturnRequest;

import java.math.BigDecimal;
import java.util.List;

/**
 * 订单服务接口
 * 覆盖下单、确认收货、托管结算、退货核心业务，以及订单/退货查询
 */
public interface OrderService {

    /**
     * 一键下单：购物车多个商品生成主订单+多条明细，扣钱包，货款入托管
     * @param userId    买家用户ID
     * @param usePoints 本次使用积分数（100积分=1元），可为 null 表示不用积分
     * @return 生成的订单ID
     */
    Long placeOrder(Long userId, Integer usePoints);

    /**
     * 按议价成交价下单：一次只买 1 件，复用扣款/扣库存/托管/积分逻辑
     * 调用前需由议价服务完成报价状态抢占，防止一次议价重复低价购买
     * @param userId    买家用户ID
     * @param productId 商品ID
     * @param price     成交价（买家出价）
     * @return 生成的订单ID
     */
    Long placeBargainOrder(Long userId, Long productId, BigDecimal price);

    /**
     * 商家发货：把本店在该订单下的全部待发货明细置为待收货
     * 所有明细都已发货时订单转为待收货(2)
     * @param merchantId 商家ID
     * @param orderId    订单ID
     * @param remark     发货备注（可选）
     */
    void ship(Long merchantId, Long orderId, String remark);

    /**
     * 确认收货：按商家等级计算手续费，托管金额扣手续费后转入商家钱包
     * 手动确认与7天自动确认共用此方法
     * @param orderId 订单ID
     */
    void confirmReceipt(Long orderId);

    /**
     * 发起退货申请：仅确认收货后24小时内允许，超时抛业务异常
     * @param userId      买家用户ID
     * @param orderItemId 订单明细ID
     * @param reason      退货原因
     */
    void applyReturn(Long userId, Long orderItemId, String reason);

    /**
     * 退货审核（商家操作）：审核通过则退款给买家钱包
     * @param merchantId 商家ID
     * @param returnId   退货申请ID
     * @param approve    是否通过
     * @param remark     审核备注
     */
    void auditReturn(Long merchantId, Long returnId, boolean approve, String remark);

    /**
     * 我的订单列表（分页，可按状态筛选）
     */
    IPage<OrderVO> listOrders(Long userId, Integer status, Integer page, Integer size);

    /**
     * 订单详情（含明细列表），校验归属
     */
    OrderVO orderDetail(Long userId, Long orderId);

    /**
     * 商家查看自己店铺的订单明细（分页）
     * 返回值已合并订单主表与买家信息，前端可直接展示完整订单
     */
    IPage<MerchantOrderVO> listMerchantOrders(Long merchantId, Integer page, Integer size);

    /**
     * 商家查看待处理的退货申请（分页）
     */
    IPage<ReturnRequest> listMerchantReturns(Long merchantId, Integer page, Integer size);

    /**
     * 我的退货申请列表
     */
    List<ReturnRequest> listMyReturns(Long userId);
}
