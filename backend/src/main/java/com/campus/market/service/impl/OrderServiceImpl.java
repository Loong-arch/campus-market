package com.campus.market.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.market.common.BusinessException;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.MerchantOrderVO;
import com.campus.market.dto.OrderAppointmentVO;
import com.campus.market.dto.OrderVO;
import com.campus.market.entity.*;
import com.campus.market.mapper.*;
import com.campus.market.service.OrderAppointmentService;
import com.campus.market.service.OrderService;
import com.campus.market.service.WalletService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 订单服务实现
 * 核心业务：一键下单、确认收货、托管结算、退货、积分
 * 所有钱包/托管/库存操作都在 @Transactional 事务内，防止数据不一致
 */
@Slf4j
@Service
public class OrderServiceImpl implements OrderService {

    /** 账户类型常量 */
    private static final int OWNER_TYPE_USER = 0;     // 普通用户
    private static final int OWNER_TYPE_MERCHANT = 1; // 商家
    private static final int OWNER_TYPE_PLATFORM = 2; // 平台（虚拟账户，owner_id 固定为 0）

    /** 平台虚拟钱包的 owner_id */
    private static final long PLATFORM_OWNER_ID = 0L;

    /** 钱包流水类型常量 */
    private static final int RECORD_RECHARGE = 1;   // 充值
    private static final int RECORD_CONSUME = 2;    // 消费
    private static final int RECORD_INCOME = 3;     // 收入
    private static final int RECORD_REFUND = 4;     // 退款
    private static final int RECORD_FEE = 5;        // 手续费

    /** 积分兑换比例：100积分 = 1元 */
    private static final BigDecimal POINTS_TO_YUAN = new BigDecimal("100");

    @Resource
    private OrderAppointmentService orderAppointmentService;

    /** 退货时限：确认收货后24小时 */
    private static final long RETURN_WINDOW_HOURS = 24;

    @Resource
    private CartItemMapper cartItemMapper;
    @Resource
    private ProductMapper productMapper;
    @Resource
    private OrderMapper orderMapper;
    @Resource
    private OrderItemMapper orderItemMapper;
    @Resource
    private EscrowAccountMapper escrowAccountMapper;
    @Resource
    private MerchantMapper merchantMapper;
    @Resource
    private MerchantLevelMapper merchantLevelMapper;
    @Resource
    private ReturnRequestMapper returnRequestMapper;
    @Resource
    private BuyerReviewMapper buyerReviewMapper;
    @Resource
    private ProductImageMapper productImageMapper;
    @Resource
    private UserMapper userMapper;
    @Resource
    private ProductReviewMapper productReviewMapper;
    @Resource
    private WalletRecordMapper walletRecordMapper;

    @Resource
    private WalletService walletService;

    @Resource
    private com.campus.market.service.BuyerBlacklistService blacklistService;

    /**
     * 一键下单（整个方法一个数据库事务）
     *
     * 业务流程：
     * 1. 读取购物车（支持跨商家多个商品）
     * 2. 校验商品已发布、库存充足，计算商品总额
     * 3. 处理积分抵扣（100积分=1元）
     * 4. 原子扣钱包余额（余额不足则整个事务回滚）
     * 5. 原子扣商品库存（防止超卖）
     * 6. 生成主订单 + 多条订单明细
     * 7. 每笔明细的货款写入托管账户
     * 8. 按实付金额发放积分（1元=1积分）
     * 9. 清空购物车
     */

    /**⼀键下单：读购物⻋ → 校验库存 → 算⾦额 → 积分抵扣 →
     扣余额 → 扣库存 → 建主订单+明细 → 货款⼊托管 → 发积
     分 → 清空购物⻋，全程单事务**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long placeOrder(Long userId, Integer usePoints) {
        // ===== 0. 账号状态与黑名单校验（平台级/商家级） =====
        blacklistService.assertUserActive(userId);
        // ===== 1. 读取购物车 =====
        List<CartItem> cartItems = cartItemMapper.selectList(
                new LambdaQueryWrapper<CartItem>().eq(CartItem::getUserId, userId));
        if (CollUtil.isEmpty(cartItems)) {
            throw new BusinessException("购物车为空，无法下单");
        }

        // ===== 2. 批量加载商品，构建商品映射 =====
        List<Long> productIds = cartItems.stream().map(CartItem::getProductId).collect(Collectors.toList());
        List<Product> products = productMapper.selectBatchIds(productIds);
        Map<Long, Product> productMap = products.stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        // 购物车可能跨商家：逐个商品所属商家校验黑名单，任一命中即整单拦截
        List<Long> cartMerchantIds = products.stream().map(Product::getMerchantId)
                .distinct().collect(Collectors.toList());
        blacklistService.assertCanBuy(userId, cartMerchantIds);

        // 批量取商品首图，作为订单明细的图片快照（后续商品改图/下架不影响历史订单展示）
        Map<Long, String> coverMap = new HashMap<>();
        productImageMapper.selectList(new LambdaQueryWrapper<ProductImage>()
                        .in(ProductImage::getProductId, productIds)
                        .orderByAsc(ProductImage::getSortOrder)
                        .orderByAsc(ProductImage::getId))
                .forEach(img -> coverMap.putIfAbsent(img.getProductId(), img.getImageUrl()));

        // ===== 3. 校验商品状态与库存，计算商品总额 =====
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (CartItem item : cartItems) {
            Product product = productMap.get(item.getProductId());
            // 商品必须存在且状态为「已发布」(2)
            if (product == null || product.getStatus() != 2) {
                throw new BusinessException("商品不存在或未上架");
            }
            // 库存必须充足
            if (product.getStock() < item.getQuantity()) {
                throw new BusinessException("商品[" + product.getName() + "]库存不足");
            }
            // 累加：单价 * 数量
            totalAmount = totalAmount.add(
                    product.getDiscountPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        }

        // ===== 4. 积分抵扣：100积分 = 1元 =====
        BigDecimal pointsDeduct = BigDecimal.ZERO;
        int pointsCost = 0;
        if (usePoints != null && usePoints > 0) {
            pointsCost = usePoints;
            // 积分换算成抵扣金额，向下取整
            pointsDeduct = new BigDecimal(usePoints)
                    .divide(POINTS_TO_YUAN, 2, RoundingMode.DOWN);
            // 抵扣金额不能超过订单总额
            if (pointsDeduct.compareTo(totalAmount) > 0) {
                pointsDeduct = totalAmount;
                pointsCost = totalAmount.multiply(POINTS_TO_YUAN).intValue();
            }
        }
        // 实付金额 = 商品总额 - 积分抵扣
        BigDecimal actualAmount = totalAmount.subtract(pointsDeduct);

        // ===== 5. 扣积分（如果使用了积分） =====
        if (pointsCost > 0) {
            // 积分不足时抛异常，事务回滚
            walletService.deductPoints(OWNER_TYPE_USER, userId, pointsCost, null, "下单抵扣积分");
        }

        // ===== 6. 扣钱包余额（原子扣款，防止并发超扣） =====
        if (actualAmount.compareTo(BigDecimal.ZERO) > 0) {
            // deductBalance 内部用 balance >= amount 条件更新，余额不足返回0行抛异常
            walletService.deductBalance(OWNER_TYPE_USER, userId, actualAmount, RECORD_CONSUME, null, "下单支付");
        }

        // ===== 7. 扣商品库存（原子扣库存，防止超卖） =====
        for (CartItem item : cartItems) {
            // deductStock 内部用 stock >= quantity 条件更新，库存不足返回0行抛异常
            int rows = productMapper.deductStock(item.getProductId(), item.getQuantity());
            if (rows == 0) {
                throw new BusinessException("商品库存不足，下单失败");
            }
        }

        // ===== 8. 生成主订单 =====
        Order order = new Order();
        order.setOrderNo(generateOrderNo());
        order.setUserId(userId);
        order.setTotalAmount(totalAmount);
        order.setPointsDeduct(pointsDeduct);
        order.setActualAmount(actualAmount);
        order.setStatus(1);               // 1=已付款待商家发货
        order.setOrderTime(LocalDateTime.now()); // 下单时间，用于7天自动确认
        orderMapper.insert(order);

        // ===== 9. 生成订单明细 + 托管账户 =====
        for (CartItem item : cartItems) {
            Product product = productMap.get(item.getProductId());
            BigDecimal subtotal = product.getDiscountPrice()
                    .multiply(BigDecimal.valueOf(item.getQuantity()));

            // 9.1 订单明细（归属对应商家）
            OrderItem orderItem = new OrderItem();
            orderItem.setOrderId(order.getId());
            orderItem.setMerchantId(product.getMerchantId());
            orderItem.setProductId(product.getId());
            orderItem.setProductName(product.getName());
            orderItem.setProductImage(coverMap.get(product.getId()));
            orderItem.setPrice(product.getDiscountPrice());
            orderItem.setQuantity(item.getQuantity());
            orderItem.setSubtotal(subtotal);
            orderItem.setStatus(0); // 0=待发货，商家发货后置为2待收货
            orderItemMapper.insert(orderItem);

            // 9.2 托管账户：货款先进入系统中间托管账户
            EscrowAccount escrow = new EscrowAccount();
            escrow.setOrderItemId(orderItem.getId());
            escrow.setOrderId(order.getId());
            escrow.setMerchantId(product.getMerchantId());
            escrow.setBuyerId(userId);
            escrow.setAmount(subtotal);           // 托管金额
            escrow.setFeeRate(BigDecimal.ZERO);   // 费率在结算时确定
            escrow.setFeeAmount(BigDecimal.ZERO);
            escrow.setSettleAmount(BigDecimal.ZERO);
            escrow.setStatus(0);                  // 0=托管中
            escrowAccountMapper.insert(escrow);
        }

        // ===== 10. 发放积分：实付金额 1元 = 1积分 =====
        int earnedPoints = actualAmount.setScale(0, RoundingMode.DOWN).intValue();
        if (earnedPoints > 0) {
            walletService.addPoints(OWNER_TYPE_USER, userId, earnedPoints, order.getId(), "下单获得积分");
        }

        // ===== 11. 清空购物车 =====
        cartItemMapper.delete(new LambdaQueryWrapper<CartItem>().eq(CartItem::getUserId, userId));

        log.info("订单 {} 创建成功，用户 {}，总额 {}，抵扣 {}，实付 {}",
                order.getOrderNo(), userId, totalAmount, pointsDeduct, actualAmount);
        return order.getId();
    }

    /**
     * 按议价成交价下单（整个方法一个数据库事务）
     *
     * 口径：成交价 = 买家出价，一次议价只买 1 件；
     * 与购物车下单共用同一套扣款、扣库存、托管、积分逻辑，不另写支付通道。
     * 报价状态抢占由议价服务在调用前完成，本方法只负责订单与资金动作。
     */

    /**议价成交下单，复⽤扣款/托管/积分逻辑，差别是按约定价、只买 1 件**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long placeBargainOrder(Long userId, Long productId, BigDecimal price) {
        // ===== 0. 账号状态与黑名单校验 =====
        blacklistService.assertUserActive(userId);
        // ===== 1. 参数与商品校验 =====
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("成交价异常，无法下单");
        }
        Product product = productMapper.selectById(productId);
        if (product == null || product.getStatus() == null || product.getStatus() != 2) {
            throw new BusinessException("商品已下架，无法下单");
        }
        blacklistService.assertCanBuy(userId, java.util.Collections.singletonList(product.getMerchantId()));
        if (product.getAllowBargain() == null || product.getAllowBargain() != 1) {
            throw new BusinessException("商品已关闭议价，无法按议价下单");
        }
        if (product.getStock() == null || product.getStock() < 1) {
            throw new BusinessException("商品库存不足，下单失败");
        }

        // ===== 2. 扣钱包余额（原子扣款，余额不足抛异常回滚） =====
        walletService.deductBalance(OWNER_TYPE_USER, userId, price, RECORD_CONSUME, null, "议价下单支付");

        // ===== 3. 扣库存并加销量（与普通下单同一口径：stock>=1 条件更新） =====
        int rows = productMapper.deductStock(productId, 1);
        if (rows == 0) {
            throw new BusinessException("商品库存不足，下单失败");
        }

        // ===== 4. 生成主订单（议价不参与积分抵扣） =====
        Order order = new Order();
        order.setOrderNo(generateOrderNo());
        order.setUserId(userId);
        order.setTotalAmount(price);
        order.setPointsDeduct(BigDecimal.ZERO);
        order.setActualAmount(price);
        order.setStatus(1);                      // 1=已付款待商家发货
        order.setOrderTime(LocalDateTime.now());
        orderMapper.insert(order);

        // ===== 5. 生成订单明细 + 托管账户 =====
        String cover = productImageMapper.selectList(new LambdaQueryWrapper<ProductImage>()
                        .eq(ProductImage::getProductId, productId)
                        .orderByAsc(ProductImage::getSortOrder)
                        .orderByAsc(ProductImage::getId)
                        .last("LIMIT 1"))
                .stream().findFirst().map(ProductImage::getImageUrl).orElse(null);

        OrderItem orderItem = new OrderItem();
        orderItem.setOrderId(order.getId());
        orderItem.setMerchantId(product.getMerchantId());
        orderItem.setProductId(product.getId());
        orderItem.setProductName(product.getName());
        orderItem.setProductImage(cover);
        orderItem.setPrice(price);
        orderItem.setQuantity(1);                // 一次议价只买 1 件
        orderItem.setSubtotal(price);
        orderItem.setStatus(0);                  // 0=待发货，商家发货后置为2待收货
        orderItemMapper.insert(orderItem);

        EscrowAccount escrow = new EscrowAccount();
        escrow.setOrderItemId(orderItem.getId());
        escrow.setOrderId(order.getId());
        escrow.setMerchantId(product.getMerchantId());
        escrow.setBuyerId(userId);
        escrow.setAmount(price);
        escrow.setFeeRate(BigDecimal.ZERO);
        escrow.setFeeAmount(BigDecimal.ZERO);
        escrow.setSettleAmount(BigDecimal.ZERO);
        escrow.setStatus(0);                     // 0=托管中
        escrowAccountMapper.insert(escrow);

        // ===== 6. 发放积分：实付金额 1元 = 1积分 =====
        int earnedPoints = price.setScale(0, RoundingMode.DOWN).intValue();
        if (earnedPoints > 0) {
            walletService.addPoints(OWNER_TYPE_USER, userId, earnedPoints, order.getId(), "下单获得积分");
        }

        log.info("议价订单 {} 创建成功，用户 {}，商品 {}，成交价 {}",
                order.getOrderNo(), userId, productId, price);
        return order.getId();
    }

    /**
     * 确认收货 + 托管结算（整个方法一个数据库事务）
     *
     * 业务流程：
     * 1. 校验订单状态可确认收货
     * 2. 逐条订单明细结算：
     *    - 按商家等级查费率，计算手续费 = 托管金额 * 费率
     *    - 结算金额 = 托管金额 - 手续费
     *    - 托管账户标记已结算
     *    - 结算金额转入商家钱包
     * 3. 更新订单状态为已完成，记录确认收货时间
     *
     * 手动确认收货、7天自动确认收货都调用此方法
     */

    /**确认收货结算：逐条托管账⼾按商家等级算⼿续费 → 商家
     ⼊账 + 平台⼿续费⼊账 → 明细/主单置完成；⼿动确认与 7
     天定时任务共⽤**/
    /** 商家发货：本店明细 0→2；全部明细发齐后订单 1→2 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ship(Long merchantId, Long orderId, String remark) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        if (order.getStatus() == null || (order.getStatus() != 1 && order.getStatus() != 2)) {
            throw new BusinessException("订单当前状态不可发货");
        }
        Long mine = orderItemMapper.selectCount(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, orderId)
                .eq(OrderItem::getMerchantId, merchantId));
        if (mine == null || mine == 0) {
            throw new BusinessException("无权操作该订单");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = orderItemMapper.update(null, new LambdaUpdateWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, orderId)
                .eq(OrderItem::getMerchantId, merchantId)
                .eq(OrderItem::getStatus, 0)
                .set(OrderItem::getStatus, 2)
                .set(OrderItem::getShipTime, now)
                .set(OrderItem::getShipRemark, trimToNull(remark)));
        if (rows == 0) {
            throw new BusinessException("本店订单已发货，请刷新后重试");
        }
        // 所有商家都发齐后，订单进入待收货
        Long unshipped = orderItemMapper.selectCount(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, orderId)
                .ne(OrderItem::getStatus, 2));
        if (unshipped != null && unshipped == 0 && order.getStatus() == 1) {
            order.setStatus(2);
            orderMapper.updateById(order);
        }
        log.info("订单 {} 商家 {} 发货 {} 条明细", order.getOrderNo(), merchantId, rows);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmReceipt(Long orderId) {
        // ===== 1. 校验订单 =====
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        // 仅「已发货(2)」待收货状态可确认收货
        if (order.getStatus() != 2) {
            if (order.getStatus() != null && order.getStatus() == 1) {
                throw new BusinessException("商家尚未全部发货，暂不能确认收货");
            }
            throw new BusinessException("订单状态不允许确认收货");
        }

        // ===== 2. 前置校验：全部发货 + 全部约定已确认（存量订单免追溯） =====
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId));
        if (!isLegacyOrder(orderId, items)) {
            boolean allShipped = !items.isEmpty();
            for (OrderItem item : items) {
                if (item.getStatus() == null || item.getStatus() != 2) {
                    allShipped = false;
                    break;
                }
            }
            boolean allAppointed = orderAppointmentService.allConfirmed(orderId);
            if (!allShipped || !allAppointed) {
                StringBuilder reason = new StringBuilder();
                if (!allShipped) {
                    reason.append("商家尚未全部发货");
                }
                if (!allAppointed) {
                    if (reason.length() > 0) {
                        reason.append("，且");
                    }
                    reason.append("尚未完成交易约定");
                }
                throw new BusinessException(reason.append("，暂不能确认收货").toString());
            }
        }

        // ===== 3. 逐条结算订单明细 =====
        for (OrderItem item : items) {
            // 2.1 查询该明细的托管账户（仅处理「托管中」状态，保证幂等）
            EscrowAccount escrow = escrowAccountMapper.selectOne(new LambdaQueryWrapper<EscrowAccount>()
                    .eq(EscrowAccount::getOrderItemId, item.getId())
                    .eq(EscrowAccount::getStatus, 0));
            if (escrow == null) {
                // 已结算/已退款则跳过，避免重复结算
                continue;
            }

            // 2.2 根据商家等级计算手续费
            Merchant merchant = merchantMapper.selectById(item.getMerchantId());
            MerchantLevel level = merchantLevelMapper.selectById(merchant.getLevel());
            BigDecimal feeRate = level.getFeeRate(); // 如 0.0010 / 0.0020 / 0.0050 ...
            // 手续费 = 托管金额 * 费率，四舍五入保留2位
            BigDecimal feeAmount = escrow.getAmount().multiply(feeRate).setScale(2, RoundingMode.HALF_UP);
            // 结算金额 = 托管金额 - 手续费
            BigDecimal settleAmount = escrow.getAmount().subtract(feeAmount);

            // 2.3 原子结算托管账户：托管中(0) -> 已结算(1)
            //     WHERE status = 0 保证并发/重复确认收货时只有一个请求更新成功，
            //     其余请求受影响行数为 0，直接跳过打款，避免重复结算
            int settled = escrowAccountMapper.settle(escrow.getId(), feeRate, feeAmount, settleAmount,
                    LocalDateTime.now());
            if (settled == 0) {
                continue;
            }

            // 2.4 结算金额（扣手续费后）转入商家钱包
            walletService.addBalance(OWNER_TYPE_MERCHANT, item.getMerchantId(),
                    settleAmount, RECORD_INCOME, orderId, "订单结算收入");

            // 2.5 手续费入平台虚拟钱包（owner_type=2, owner_id=0），写 type=5 手续费流水
            //     平台钱包不存在时由 getWallet 按需开户，(owner_type, owner_id) 唯一索引防并发重复开户
            if (feeAmount.compareTo(BigDecimal.ZERO) > 0) {
                walletService.addBalance(OWNER_TYPE_PLATFORM, PLATFORM_OWNER_ID,
                        feeAmount, RECORD_FEE, orderId, "订单结算手续费（明细ID " + item.getId() + "）");
            }

            // 2.6 更新订单明细状态为已完成
            item.setStatus(3);
            orderItemMapper.updateById(item);
        }

        // ===== 3. 更新订单状态与确认收货时间 =====
        order.setStatus(3); // 已完成
        order.setConfirmTime(LocalDateTime.now()); // 用于24小时退货窗口
        orderMapper.updateById(order);

        // 4. 确认收货即视为交易完成，自动关闭该订单下未完成的交易约定
        orderAppointmentService.closeByOrder(orderId);

        log.info("订单 {} 确认收货并结算完成", order.getOrderNo());
    }

    /**
     * 发起退货申请（整个方法一个数据库事务）
     *
     * 关键校验：只有「确认收货时间」到现在不超过24小时才允许申请，超时抛业务异常
     */

    /**退货申请，强校验 confirmTime + 24h**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void applyReturn(Long userId, Long orderItemId, String reason) {
        // ===== 1. 查询订单明细及所属订单，校验归属 =====
        OrderItem item = orderItemMapper.selectById(orderItemId);
        if (item == null) {
            throw new BusinessException("订单明细不存在");
        }
        Order order = orderMapper.selectById(item.getOrderId());
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BusinessException("无权操作该订单");
        }

        // ===== 2. 校验订单已确认收货（已完成 3 或部分退款 5，部分退款后其余明细仍可退） =====
        if (order.getStatus() != 3 && order.getStatus() != 5) {
            throw new BusinessException(ResultCode.ORDER_NOT_CONFIRMED);
        }

        // ===== 2.1 校验明细本身处于「已完成(3)」，退款中/已退款的明细不允许重复申请 =====
        if (item.getStatus() == null || item.getStatus() != 3) {
            throw new BusinessException("该商品当前状态不可申请退货");
        }

        // ===== 3. 校验24小时退货时限 =====
        LocalDateTime confirmTime = order.getConfirmTime();
        if (confirmTime == null) {
            throw new BusinessException("订单缺少确认收货时间");
        }
        // 确认收货时间 + 24小时 < 当前时间，则超时
        if (LocalDateTime.now().isAfter(confirmTime.plusHours(RETURN_WINDOW_HOURS))) {
            throw new BusinessException(ResultCode.RETURN_TIME_EXPIRED);
        }

        // ===== 4. 校验该明细未重复申请退货 =====
        Long count = returnRequestMapper.selectCount(new LambdaQueryWrapper<ReturnRequest>()
                .eq(ReturnRequest::getOrderItemId, orderItemId));
        if (count != null && count > 0) {
            throw new BusinessException("该商品已提交退货申请，请勿重复申请");
        }

        // ===== 5. 创建退货申请（待商家审核） =====
        ReturnRequest returnRequest = new ReturnRequest();
        returnRequest.setOrderId(order.getId());
        returnRequest.setOrderItemId(orderItemId);
        returnRequest.setUserId(userId);
        returnRequest.setMerchantId(item.getMerchantId());
        returnRequest.setReason(reason);
        returnRequest.setStatus(0); // 0=待审核
        returnRequest.setApplyTime(LocalDateTime.now()); // 记录发起时间
        returnRequestMapper.insert(returnRequest);

        // ===== 6. 明细置为「退款中(4)」，主表暂不变化，待商家审核通过后再汇总 =====
        item.setStatus(4);
        orderItemMapper.updateById(item);

        log.info("用户 {} 对订单明细 {} 发起退货申请", userId, orderItemId);
    }

    /**
     * 退货审核（整个方法一个数据库事务）
     *
     * 审核通过：托管金额已结算给商家，此时从商家钱包扣回退款、退回买家钱包
     */

    /**退货审核：通过则从商家钱包扣回 → 退买家；刷新订单主
     单状态；整单退货时⼿续费冲正**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void auditReturn(Long merchantId, Long returnId, boolean approve, String remark) {
        // ===== 1. 校验退货申请状态与归属 =====
        ReturnRequest returnRequest = returnRequestMapper.selectById(returnId);
        if (returnRequest == null) {
            throw new BusinessException("退货申请不存在");
        }
        if (returnRequest.getStatus() != 0) {
            throw new BusinessException("退货申请已处理，不能重复审核");
        }
        if (!returnRequest.getMerchantId().equals(merchantId)) {
            throw new BusinessException("无权审核该退货申请");
        }

        // ===== 1.1 锁定订单行：同一订单的多条退货审核串行化，保证明细汇总与手续费冲正只发生一次 =====
        orderMapper.selectForUpdate(returnRequest.getOrderId());

        // ===== 2. 原子占用审核权：仅「待审核(0)」可迁移，防并发重复退款 =====
        int audited = returnRequestMapper.audit(returnId, approve ? 1 : 2,
                LocalDateTime.now(), merchantId, remark);
        if (audited == 0) {
            throw new BusinessException("退货申请已处理，不能重复审核");
        }

        OrderItem item = orderItemMapper.selectById(returnRequest.getOrderItemId());
        if (approve) {
            // ===== 审核通过：退款，并把明细置为「已退款(5)」 =====
            // 查询已结算的托管账户（货款此时已在商家钱包）
            EscrowAccount escrow = escrowAccountMapper.selectOne(new LambdaQueryWrapper<EscrowAccount>()
                    .eq(EscrowAccount::getOrderItemId, returnRequest.getOrderItemId()));
            if (escrow != null && escrow.getStatus() == 1) {
                BigDecimal refundAmount = escrow.getSettleAmount();
                // 从商家钱包扣回退款（商家钱包余额不足时抛异常，事务回滚）
                walletService.deductBalance(OWNER_TYPE_MERCHANT, merchantId,
                        refundAmount, RECORD_REFUND, returnRequest.getOrderId(), "退货退款扣回");
                // 退款退回买家钱包
                walletService.addBalance(OWNER_TYPE_USER, returnRequest.getUserId(),
                        refundAmount, RECORD_REFUND, returnRequest.getOrderId(), "退货退款到账");
                // 托管账户标记为已退款
                escrow.setStatus(2);
                escrowAccountMapper.updateById(escrow);
            }
            if (item != null) {
                item.setStatus(5); // 5=已退款
                orderItemMapper.updateById(item);
            }
        } else {
            // ===== 审核拒绝：明细从「退款中(4)」恢复为「已完成(3)」，主表保持成交 =====
            if (item != null && item.getStatus() != null && item.getStatus() == 4) {
                item.setStatus(3);
                orderItemMapper.updateById(item);
            }
        }

        // ===== 3. 汇总订单主表状态：全部明细已退款→6 已退款；部分退款→5；否则仍为3 =====
        boolean fullyRefundedNow = refreshOrderRefundStatus(returnRequest.getOrderId());

        // ===== 4. 整单退货：手续费连带冲正（部分退货不退费） =====
        if (approve && fullyRefundedNow) {
            reverseWholeOrderFee(returnRequest.getOrderId(), returnRequest.getUserId());
        }

        log.info("退货申请 {} 审核结果：{}", returnId, approve ? "通过" : "拒绝");
    }

    /**
     * 按订单明细的退款结果汇总订单主表状态
     * 全部明细已退款(5) → 6 已退款（整单退款终态）
     * 部分明细已退款(5) → 5 部分退款（仍有成交）
     * 没有已退款明细 → 3 已完成
     * 明细退款中(4) 不计入已退款，主表保持当前成交状态
     */
    private boolean refreshOrderRefundStatus(Long orderId) {
        if (orderId == null) {
            return false;
        }
        // FOR UPDATE 当前读：并发审核时能看到其他事务已提交的明细状态
        List<OrderItem> items = orderItemMapper.selectList(
                new LambdaQueryWrapper<OrderItem>()
                        .eq(OrderItem::getOrderId, orderId)
                        .last("FOR UPDATE"));
        if (CollUtil.isEmpty(items)) {
            return false;
        }
        boolean allRefunded = items.stream()
                .allMatch(i -> i.getStatus() != null && i.getStatus() == 5);
        boolean anyRefunded = items.stream()
                .anyMatch(i -> i.getStatus() != null && i.getStatus() == 5);
        int targetStatus = allRefunded ? 6 : (anyRefunded ? 5 : 3);
        // 条件更新：只允许 3/5 之间迁移，整单退款终态 6 不会被重复迁移
        int rows = orderMapper.updateRefundStatus(orderId, targetStatus);
        return targetStatus == 6 && rows == 1;
    }

    /**
     * 整单退货时冲正该订单已收取的手续费
     * 规则：
     * 1. 仅当平台确实收到过该订单的手续费（存在 type=5 正数流水）才冲正；
     *    历史 6 条已结算订单未入平台账，不追溯、不补记，退货时也不会凭空冲正；
     * 2. 平台钱包写 type=5 负数流水（手续费冲正），买家钱包写 type=4 退款流水（手续费退回）；
     * 3. 买家此前按 settle_amount 逐条收到退款，这里补退手续费后合计即商品小计全额；
     * 4. 调用时机受订单状态 6 的条件更新保护，整单只冲正一次。
     */
    private void reverseWholeOrderFee(Long orderId, Long buyerId) {
        List<WalletRecord> feeRecords = walletRecordMapper.selectList(new LambdaQueryWrapper<WalletRecord>()
                .eq(WalletRecord::getType, RECORD_FEE)
                .eq(WalletRecord::getOrderId, orderId)
                .gt(WalletRecord::getAmount, BigDecimal.ZERO));
        if (CollUtil.isEmpty(feeRecords)) {
            // 历史订单未收手续费入平台账，不追溯冲正
            return;
        }
        BigDecimal feeTotal = feeRecords.stream()
                .map(WalletRecord::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (feeTotal.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        // 平台冲正：手续费原路退出平台钱包（允许历史账户余额不足时出现负数，不阻断买家退款）
        walletService.addBalance(OWNER_TYPE_PLATFORM, PLATFORM_OWNER_ID,
                feeTotal.negate(), RECORD_FEE, orderId, "整单退货手续费冲正");
        // 手续费退回买家，使买家最终拿到商品小计全额
        walletService.addBalance(OWNER_TYPE_USER, buyerId,
                feeTotal, RECORD_REFUND, orderId, "整单退货手续费退回");
        log.info("订单 {} 整单退货，手续费冲正 {} 元", orderId, feeTotal);
    }

    /**买家订单列表与详情（校验归属）**/

    /**
     * 我的订单列表（分页，按状态可选筛选）
     */
    @Override
    public IPage<OrderVO> listOrders(Long userId, Integer status, Integer page, Integer size) {
        Page<Order> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, userId)
                .orderByDesc(Order::getOrderTime);
        if (status != null) {
            wrapper.eq(Order::getStatus, status);
        }
        IPage<Order> orderPage = orderMapper.selectPage(pageObj, wrapper);
        List<Order> orders = orderPage.getRecords();

        // 批量取本页订单的明细，并补齐商家店铺名，列表接口不开 N+1
        Map<Long, List<OrderItem>> itemMap = new HashMap<>();
        if (CollUtil.isNotEmpty(orders)) {
            List<Long> orderIds = orders.stream().map(Order::getId).collect(Collectors.toList());
            List<OrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                    .in(OrderItem::getOrderId, orderIds));
            fillItemMerchant(items);
            fillItemReviewed(items);
            fillItemCover(items);
            fillItemAppointment(items);
            itemMap = items.stream().collect(Collectors.groupingBy(OrderItem::getOrderId));
        }

        Page<OrderVO> voPage = new Page<>(orderPage.getCurrent(), orderPage.getSize(), orderPage.getTotal());
        List<OrderVO> vos = new ArrayList<>(orders.size());
        for (Order order : orders) {
            OrderVO vo = new OrderVO();
            BeanUtils.copyProperties(order, vo);
            vo.setItems(itemMap.getOrDefault(order.getId(), Collections.emptyList()));
            vos.add(vo);
        }
        voPage.setRecords(vos);
        return voPage;
    }

    /**
     * 订单详情（含明细列表），校验归属
     */
    @Override
    public OrderVO orderDetail(Long userId, Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BusinessException("订单不存在");
        }
        OrderVO vo = new OrderVO();
        BeanUtils.copyProperties(order, vo);
        List<OrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, orderId));
        fillItemMerchant(items);
        fillItemCover(items);
        fillItemAppointment(items);
        vo.setItems(items);
        return vo;
    }

    /** 批量补齐明细上的交易约定（按 订单+商家 匹配） */
    private void fillItemAppointment(List<OrderItem> items) {
        if (CollUtil.isEmpty(items)) {
            return;
        }
        List<Long> orderIds = items.stream().map(OrderItem::getOrderId).distinct().collect(Collectors.toList());
        Map<String, OrderAppointmentVO> appointmentMap = orderAppointmentService.mapForBuyer(orderIds);
        for (OrderItem item : items) {
            item.setAppointment(appointmentMap.get(item.getOrderId() + "_" + item.getMerchantId()));
        }
    }

    /** 批量补齐订单明细的商家店铺名/名称（买家端展示“XXX店”） */
    private void fillItemMerchant(List<OrderItem> items) {
        if (CollUtil.isEmpty(items)) {
            return;
        }
        Set<Long> merchantIds = items.stream().map(OrderItem::getMerchantId).collect(Collectors.toSet());
        Map<Long, Merchant> merchantMap = merchantMapper.selectBatchIds(merchantIds).stream()
                .collect(Collectors.toMap(Merchant::getId, Function.identity()));
        for (OrderItem item : items) {
            Merchant merchant = merchantMap.get(item.getMerchantId());
            if (merchant != null) {
                item.setShopName(merchant.getShopName());
                item.setMerchantName(merchant.getName());
            }
        }
    }

    /** 批量标记订单明细是否已评价（评价页据此区分“待评价/已评价”，避免重复评价） */
    private void fillItemReviewed(List<OrderItem> items) {
        if (CollUtil.isEmpty(items)) {
            return;
        }
        Set<Long> itemIds = items.stream().map(OrderItem::getId).collect(Collectors.toSet());
        Set<Long> reviewedIds = productReviewMapper.selectList(new LambdaQueryWrapper<ProductReview>()
                        .in(ProductReview::getOrderItemId, itemIds))
                .stream().map(ProductReview::getOrderItemId).collect(Collectors.toSet());
        for (OrderItem item : items) {
            item.setReviewed(reviewedIds.contains(item.getId()));
        }
    }

    /**
     * 历史订单明细的 product_image 快照可能为空，读取时兜底取商品当前首图
     * 只做展示兜底，不回填历史数据；新订单仍保留下单时的图片快照
     */
    private void fillItemCover(List<OrderItem> items) {
        if (CollUtil.isEmpty(items)) {
            return;
        }
        Set<Long> missingProductIds = items.stream()
                .filter(i -> StrUtil.isBlank(i.getProductImage()))
                .map(OrderItem::getProductId)
                .collect(Collectors.toSet());
        if (CollUtil.isEmpty(missingProductIds)) {
            return;
        }
        Map<Long, String> coverMap = new HashMap<>();
        productImageMapper.selectList(new LambdaQueryWrapper<ProductImage>()
                        .in(ProductImage::getProductId, missingProductIds)
                        .orderByAsc(ProductImage::getSortOrder)
                        .orderByAsc(ProductImage::getId))
                .forEach(img -> coverMap.putIfAbsent(img.getProductId(), img.getImageUrl()));
        for (OrderItem item : items) {
            if (StrUtil.isBlank(item.getProductImage())) {
                item.setProductImage(coverMap.get(item.getProductId()));
            }
        }
    }

    /**
     * 商家查看自己店铺的订单明细（分页）
     * 先按商家分页查 order_item，再批量补齐订单主表与买家信息，避免 N+1 查询
     */

    /**商家订单列表，返回 MerchantOrderVO（主单+明细+买家信息打平）**/
    @Override
    public IPage<MerchantOrderVO> listMerchantOrders(Long merchantId, Integer page, Integer size) {
        Page<OrderItem> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        IPage<OrderItem> itemPage = orderItemMapper.selectPage(pageObj, new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getMerchantId, merchantId)
                .orderByDesc(OrderItem::getCreateTime)
                .orderByDesc(OrderItem::getId));

        Page<MerchantOrderVO> result = new Page<>(itemPage.getCurrent(), itemPage.getSize(), itemPage.getTotal());
        List<OrderItem> items = itemPage.getRecords();
        if (CollUtil.isEmpty(items)) {
            result.setRecords(new ArrayList<>());
            return result;
        }

        // 1. 批量取订单主表：订单号、下单时间、实付金额、订单状态
        Set<Long> orderIds = items.stream().map(OrderItem::getOrderId).collect(Collectors.toSet());
        Map<Long, Order> orderMap = orderMapper.selectBatchIds(orderIds).stream()
                .collect(Collectors.toMap(Order::getId, Function.identity()));

        // 2. 批量取买家：账号、姓名、手机号
        Set<Long> userIds = orderMap.values().stream()
                .map(Order::getUserId).collect(Collectors.toSet());
        Map<Long, User> userMap = CollUtil.isEmpty(userIds) ? Collections.emptyMap()
                : userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        // 2.1 批量取本页明细已被评价的情况（购买评价/退货评价），用于前端展示评价入口状态
        Set<Long> itemIds = items.stream().map(OrderItem::getId).collect(Collectors.toSet());
        Set<Long> reviewedItemIds = new HashSet<>();
        Set<Long> returnReviewedItemIds = new HashSet<>();
        if (CollUtil.isNotEmpty(itemIds)) {
            buyerReviewMapper.selectList(new LambdaQueryWrapper<BuyerReview>()
                            .in(BuyerReview::getOrderItemId, itemIds))
                    .forEach(r -> {
                        if (Integer.valueOf(2).equals(r.getType())) {
                            returnReviewedItemIds.add(r.getOrderItemId());
                        } else {
                            reviewedItemIds.add(r.getOrderItemId());
                        }
                    });
        }

        // 3. 历史订单的 product_image 快照为空，兜底取商品当前首图（不修改历史数据）
        Set<Long> missingImageIds = items.stream()
                .filter(i -> StrUtil.isBlank(i.getProductImage()))
                .map(OrderItem::getProductId).collect(Collectors.toSet());
        Map<Long, String> coverMap = new HashMap<>();
        if (CollUtil.isNotEmpty(missingImageIds)) {
            productImageMapper.selectList(new LambdaQueryWrapper<ProductImage>()
                            .in(ProductImage::getProductId, missingImageIds)
                            .orderByAsc(ProductImage::getSortOrder)
                            .orderByAsc(ProductImage::getId))
                    .forEach(img -> coverMap.putIfAbsent(img.getProductId(), img.getImageUrl()));
        }

        // 4. 组装：明细字段 + 订单字段 + 买家字段
        Map<Long, OrderAppointmentVO> appointmentMap = orderAppointmentService
                .mapForMerchant(merchantId, new ArrayList<>(orderIds));
        List<MerchantOrderVO> vos = new ArrayList<>(items.size());
        for (OrderItem item : items) {
            MerchantOrderVO vo = new MerchantOrderVO();
            BeanUtils.copyProperties(item, vo);
            Order order = orderMap.get(item.getOrderId());
            if (order != null) {
                vo.setOrderNo(order.getOrderNo());
                vo.setTotalAmount(order.getTotalAmount());
                vo.setPointsDeduct(order.getPointsDeduct());
                vo.setActualAmount(order.getActualAmount());
                vo.setOrderStatus(order.getStatus());
                vo.setOrderTime(order.getOrderTime());
                vo.setConfirmTime(order.getConfirmTime());
                vo.setUserId(order.getUserId());
                User buyer = userMap.get(order.getUserId());
                if (buyer != null) {
                    vo.setBuyerUsername(buyer.getUsername());
                    vo.setBuyerName(buyer.getName());
                    vo.setBuyerPhone(buyer.getPhone());
                    vo.setBuyerGoodRate(buyer.getBuyerGoodRate());
                } else {
                    // 买家已注销（逻辑删除后不再查出），统一显示兜底昵称
                    vo.setBuyerName("已注销用户");
                }
            }
            vo.setBuyerReviewed(reviewedItemIds.contains(item.getId()));
            vo.setReturnReviewed(returnReviewedItemIds.contains(item.getId()));
            vo.setAppointment(appointmentMap.get(item.getOrderId()));
            if (StrUtil.isBlank(vo.getProductImage())) {
                vo.setProductImage(coverMap.get(item.getProductId()));
            }
            vos.add(vo);
        }
        result.setRecords(vos);
        return result;
    }

    /**退货列表的两个视⻆**/

    /**
     * 商家查看退货申请（分页）
     */
    @Override
    public IPage<ReturnRequest> listMerchantReturns(Long merchantId, Integer page, Integer size) {
        Page<ReturnRequest> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        return returnRequestMapper.selectPage(pageObj, new LambdaQueryWrapper<ReturnRequest>()
                .eq(ReturnRequest::getMerchantId, merchantId)
                .orderByDesc(ReturnRequest::getApplyTime));
    }

    /**
     * 我的退货申请列表
     */
    @Override
    public List<ReturnRequest> listMyReturns(Long userId) {
        return returnRequestMapper.selectList(new LambdaQueryWrapper<ReturnRequest>()
                .eq(ReturnRequest::getUserId, userId)
                .orderByDesc(ReturnRequest::getApplyTime));
    }

    /**
     * 生成订单号：时间戳 + 4位随机数
     */
    /**
     * 存量在途订单识别：全部明细无发货时间且从未产生交易约定
     * 新流程订单必须经商家发货才会进入待收货，因此不会被误判放行
     */
    private boolean isLegacyOrder(Long orderId, List<OrderItem> items) {
        if (items.isEmpty()) {
            return false;
        }
        for (OrderItem item : items) {
            if (item.getShipTime() != null) {
                return false;
            }
        }
        return !orderAppointmentService.hasAppointment(orderId);
    }

    /** 去首尾空格，空串转 null */
    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String generateOrderNo() {
        return DateUtil.format(new Date(), "yyyyMMddHHmmssSSS") + RandomUtil.randomNumbers(4);
    }
}
