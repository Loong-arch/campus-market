package com.campus.market.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.market.entity.Bargain;
import com.campus.market.entity.CartItem;
import com.campus.market.entity.Merchant;
import com.campus.market.entity.Order;
import com.campus.market.entity.Product;
import com.campus.market.entity.ReturnRequest;
import com.campus.market.entity.User;
import com.campus.market.mapper.BargainMapper;
import com.campus.market.mapper.BuyerReviewMapper;
import com.campus.market.mapper.CartItemMapper;
import com.campus.market.mapper.MerchantMapper;
import com.campus.market.mapper.OrderItemMapper;
import com.campus.market.mapper.OrderMapper;
import com.campus.market.mapper.OrderAppointmentMapper;
import com.campus.market.mapper.ProductMapper;
import com.campus.market.mapper.ReturnRequestMapper;
import com.campus.market.mapper.UserMapper;
import com.campus.market.service.BadgeService;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 导航红点计数实现
 * 全部采用“待处理数量”口径，数据来自业务表，处理完自然归零，无需消息表与已读状态
 */
@Service
public class BadgeServiceImpl implements BadgeService {

    /** 用户待审核状态 */
    private static final int AUDIT_PENDING = 0;
    /** 商品待审核状态 */
    private static final int PRODUCT_PENDING = 1;
    /** 订单待收货状态 */
    private static final int ORDER_PENDING_RECEIVE = 2;
    /** 退货待审核状态 */
    private static final int RETURN_PENDING = 0;
    /** 议价待商家回应状态 */
    private static final int BARGAIN_PENDING = 0;
    /** 议价已接受待买家下单状态 */
    private static final int BARGAIN_ACCEPTED = 1;

    @Resource
    private BargainMapper bargainMapper;

    @Resource
    private CartItemMapper cartItemMapper;

    @Resource
    private OrderMapper orderMapper;

    @Resource
    private OrderItemMapper orderItemMapper;

    @Resource
    private OrderAppointmentMapper orderAppointmentMapper;

    @Resource
    private ReturnRequestMapper returnRequestMapper;

    @Resource
    private BuyerReviewMapper buyerReviewMapper;

    @Resource
    private ProductMapper productMapper;

    @Resource
    private UserMapper userMapper;

    @Resource
    private MerchantMapper merchantMapper;


    /**按⻆⾊统计各菜单的「待处理数量」，key 是菜单路由，value 是数量。不落消息表、不维护已读状态——纯计
     数，前端低频轮询。管理员看审核数，商家看议价/退货数，⽤⼾看议价结果数**/
    @Override
    public Map<String, Integer> countByRole(String role, Long userId) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        if ("user".equals(role)) {
            // 购物车：待结算商品条目数（付款/删除后减少）
            counts.put("/user/cart", toInt(cartItemMapper.selectCount(
                    new LambdaQueryWrapper<CartItem>().eq(CartItem::getUserId, userId))));
            // 我的订单：待发货 + 待收货订单数（确认收货后归零）
            counts.put("/user/orders", toInt(orderMapper.selectCount(
                    new LambdaQueryWrapper<Order>()
                            .eq(Order::getUserId, userId)
                            .in(Order::getStatus, 1, 2))));
            // 我的评价：已完成但尚未评价的明细数
            counts.put("/user/reviews", toInt(orderItemMapper.countPendingReview(userId)));
            // 我的议价：商家已接受且仍在24小时下单有效期内的报价数
            counts.put("/user/bargains", toInt(bargainMapper.selectCount(
                    new LambdaQueryWrapper<Bargain>()
                            .eq(Bargain::getBuyerId, userId)
                            .eq(Bargain::getStatus, BARGAIN_ACCEPTED)
                            .gt(Bargain::getExpireTime, LocalDateTime.now()))));
        } else if ("merchant".equals(role)) {
            // 商品管理：待审核商品数（管理员审核后减少）
            counts.put("/merchant/products", toInt(productMapper.selectCount(
                    new LambdaQueryWrapper<Product>()
                            .eq(Product::getMerchantId, userId)
                            .eq(Product::getStatus, PRODUCT_PENDING))));
            // 订单管理：待发货+待收货明细数 + 待商家确认的交易约定数（买家确认收货后减少）
            counts.put("/merchant/orders", toInt(orderItemMapper.countMerchantPendingReceive(userId))
                    + orderAppointmentMapper.countMerchantPending(userId));
            // 退货处理：待审核退货申请数
            counts.put("/merchant/returns", toInt(returnRequestMapper.selectCount(
                    new LambdaQueryWrapper<ReturnRequest>()
                            .eq(ReturnRequest::getMerchantId, userId)
                            .eq(ReturnRequest::getStatus, RETURN_PENDING))));
            // 议价处理：待回应且未过期的报价数
            counts.put("/merchant/bargains", toInt(bargainMapper.selectCount(
                    new LambdaQueryWrapper<Bargain>()
                            .eq(Bargain::getMerchantId, userId)
                            .eq(Bargain::getStatus, BARGAIN_PENDING)
                            .gt(Bargain::getExpireTime, LocalDateTime.now()))));
            // 买家评价：待评价的已完成购买明细 + 待评价的已退款退货明细
            counts.put("/merchant/buyer-reviews",
                    buyerReviewMapper.countPendingPurchase(userId) + buyerReviewMapper.countPendingReturn(userId));
        } else if ("admin".equals(role)) {
            // 用户审核：待审核注册用户数
            counts.put("/admin/user-audit", toInt(userMapper.selectCount(
                    new LambdaQueryWrapper<User>().eq(User::getStatus, AUDIT_PENDING))));
            // 商家审核：待审核商家数
            counts.put("/admin/merchant-audit", toInt(merchantMapper.selectCount(
                    new LambdaQueryWrapper<Merchant>().eq(Merchant::getStatus, AUDIT_PENDING))));
            // 商品审核：待审核商品数
            counts.put("/admin/product-audit", toInt(productMapper.selectCount(
                    new LambdaQueryWrapper<Product>().eq(Product::getStatus, PRODUCT_PENDING))));
        }
        return counts;
    }

    /** MyBatis-Plus selectCount 返回 Long，统一转 int */
    private int toInt(Long value) {
        return value == null ? 0 : value.intValue();
    }

    /** 自定义 @Select 计数返回 Integer，统一转 int */
    private int toInt(Integer value) {
        return value == null ? 0 : value;
    }
}
