package com.campus.market.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import cn.hutool.core.util.StrUtil;
import com.campus.market.common.BusinessException;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.BuyerReviewGroupVO;
import com.campus.market.dto.BuyerReviewItemVO;
import com.campus.market.dto.BuyerReviewPendingVO;
import com.campus.market.dto.BuyerReviewStatsVO;
import com.campus.market.dto.BuyerReviewSummaryVO;
import com.campus.market.dto.MyMerchantReviewVO;
import com.campus.market.dto.MyReceivedBuyerReviewVO;
import com.campus.market.dto.MyReviewVO;
import com.campus.market.dto.ProductReviewVO;
import com.campus.market.dto.ReviewDTO;
import com.campus.market.entity.*;
import com.campus.market.mapper.*;
import com.campus.market.service.ReviewService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 评价服务实现
 * 三类评价：买家评商品、买家评商家服务、商家评买家
 */
@Slf4j
@Service
public class ReviewServiceImpl implements ReviewService {

    @Resource
    private ProductReviewMapper productReviewMapper;

    @Resource
    private BuyerReviewMapper buyerReviewMapper;

    @Resource
    private MerchantReviewMapper merchantReviewMapper;

    @Resource
    private ProductMapper productMapper;

    @Resource
    private OrderItemMapper orderItemMapper;

    @Resource
    private OrderMapper orderMapper;

    @Resource
    private UserMapper userMapper;

    @Resource
    private MerchantMapper merchantMapper;

    @Resource
    private ProductImageMapper productImageMapper;

    @Resource
    private ReturnRequestMapper returnRequestMapper;

    /**
     * 买家评价商品
     * 校验：订单明细归属当前买家、未重复评价
     * 评价后重新计算商品好评率（平均星级 / 5 * 100）
     */

    /**买家评商品，重算商品好评率**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reviewProduct(Long userId, ReviewDTO dto) {
        // 1. 校验订单明细存在且归属当前买家（确保购买后才可评价）
        OrderItem item = orderItemMapper.selectById(dto.getOrderItemId());
        if (item == null) {
            throw new BusinessException("订单明细不存在");
        }
        Order order = orderMapper.selectById(item.getOrderId());
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BusinessException("无权评价该商品");
        }
        // 2. 校验未重复评价同一订单明细
        Long count = productReviewMapper.selectCount(new LambdaQueryWrapper<ProductReview>()
                .eq(ProductReview::getOrderItemId, dto.getOrderItemId()));
        if (count != null && count > 0) {
            throw new BusinessException("该商品已评价，请勿重复评价");
        }
        // 3. 写入商品评价
        ProductReview review = new ProductReview();
        review.setProductId(item.getProductId());
        review.setOrderItemId(dto.getOrderItemId());
        review.setUserId(userId);
        review.setContent(dto.getContent());
        review.setRating(dto.getRating());
        productReviewMapper.insert(review);
        // 4. 重新计算商品好评率
        refreshProductGoodRate(item.getProductId());
        log.info("用户 [{}] 评价商品 [{}]，星级 {}", userId, item.getProductId(), dto.getRating());
    }

    /**
     * 买家评价商家服务
     */

    /**买家评商家**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reviewMerchant(Long userId, ReviewDTO dto) {
        // 1. 校验订单存在且归属当前买家
        if (dto.getOrderId() == null) {
            throw new BusinessException("订单ID不能为空");
        }
        Order order = orderMapper.selectById(dto.getOrderId());
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BusinessException("无权评价该商家");
        }
        if (dto.getMerchantId() == null) {
            throw new BusinessException("商家ID不能为空");
        }
        // 2. 校验订单确实涉及该商家（买家从该商家购买过商品）
        Long count = orderItemMapper.selectCount(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, dto.getOrderId())
                .eq(OrderItem::getMerchantId, dto.getMerchantId()));
        if (count == null || count == 0) {
            throw new BusinessException("无权评价该商家");
        }
        // 3. 写入买家对商家服务评价
        MerchantReview review = new MerchantReview();
        review.setUserId(userId);
        review.setMerchantId(dto.getMerchantId());
        review.setOrderId(dto.getOrderId());
        review.setContent(dto.getContent());
        review.setRating(dto.getRating());
        merchantReviewMapper.insert(review);
        log.info("用户 [{}] 评价商家 [{}] 服务，星级 {}", userId, dto.getMerchantId(), dto.getRating());
    }

    /**
     * 商家评价买家
     * 被评人以订单买家为准（请求中的 userId 仅做一致性校验）；
     * 同一明细同一类型不可重复评价（唯一键兜底），评价后按聚合结果重算买家好评率
     */

    /**商家评买家，重算买家好评率**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reviewBuyer(Long merchantId, ReviewDTO dto) {
        if (dto.getOrderId() == null) {
            throw new BusinessException("订单ID不能为空");
        }
        Order order = orderMapper.selectById(dto.getOrderId());
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        Long buyerId = order.getUserId();
        // 被评人以订单买家为准，禁止伪造其他用户
        if (dto.getUserId() != null && !dto.getUserId().equals(buyerId)) {
            throw new BusinessException("买家信息与订单不一致");
        }
        // 定位评价对象：优先使用明细；旧协议只传订单时，仅允许该商家在该订单只有一件商品
        OrderItem item;
        if (dto.getOrderItemId() != null) {
            item = orderItemMapper.selectById(dto.getOrderItemId());
            if (item == null || !order.getId().equals(item.getOrderId()) || !merchantId.equals(item.getMerchantId())) {
                throw new BusinessException("无权评价该买家");
            }
        } else {
            List<OrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                    .eq(OrderItem::getOrderId, dto.getOrderId())
                    .eq(OrderItem::getMerchantId, merchantId));
            if (items.isEmpty()) {
                throw new BusinessException("无权评价该买家");
            }
            if (items.size() > 1) {
                throw new BusinessException("该订单包含多件商品，请指定订单明细后再评价");
            }
            item = items.get(0);
        }
        int type = dto.getType() == null ? 1 : dto.getType();
        if (type != 1 && type != 2) {
            throw new BusinessException("评价类型不合法");
        }
        // 状态限制：购买评价需交易完成；退货评价需退款完成且退货申请已通过
        if (type == 1) {
            if (!Integer.valueOf(3).equals(item.getStatus())) {
                throw new BusinessException("商品交易未完成，暂不可评价");
            }
        } else {
            if (!Integer.valueOf(5).equals(item.getStatus())) {
                throw new BusinessException("退货尚未完成，暂不可评价");
            }
            Long returnCount = returnRequestMapper.selectCount(new LambdaQueryWrapper<ReturnRequest>()
                    .eq(ReturnRequest::getOrderItemId, item.getId())
                    .eq(ReturnRequest::getStatus, 1));
            if (returnCount == null || returnCount == 0) {
                throw new BusinessException("退货尚未通过，暂不可评价");
            }
        }
        // 重复校验：同一明细同一类型只允许一条；唯一键兜底下并发提交
        Long exist = buyerReviewMapper.selectCount(new LambdaQueryWrapper<BuyerReview>()
                .eq(BuyerReview::getOrderItemId, item.getId())
                .eq(BuyerReview::getType, type));
        if (exist != null && exist > 0) {
            throw new BusinessException("该笔交易已评价，请勿重复评价");
        }
        BuyerReview review = new BuyerReview();
        review.setMerchantId(merchantId);
        review.setUserId(buyerId);
        review.setOrderId(order.getId());
        review.setOrderItemId(item.getId());
        review.setType(type);
        review.setContent(dto.getContent());
        review.setRating(dto.getRating());
        try {
            buyerReviewMapper.insert(review);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("该笔交易已评价，请勿重复评价");
        }
        refreshBuyerGoodRate(buyerId);
        log.info("商家 [{}] 评价买家 [{}]，明细 [{}]，类型 {}，星级 {}", merchantId, buyerId, item.getId(), type, dto.getRating());
    }

    /**改评价，全部校验「仅本⼈可改」，且不允许修改评价对象**/

    /**
     * 商家修改已发表的买家评价（仅评分与内容）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateBuyerReview(Long merchantId, Long reviewId, ReviewDTO dto) {
        BuyerReview review = buyerReviewMapper.selectById(reviewId);
        if (review == null || !merchantId.equals(review.getMerchantId())) {
            throw new BusinessException("无权修改该评价");
        }
        review.setRating(dto.getRating());
        review.setContent(dto.getContent());
        buyerReviewMapper.updateById(review);
        refreshBuyerGoodRate(review.getUserId());
        log.info("商家 [{}] 修改买家评价 [{}]，星级 {}", merchantId, reviewId, dto.getRating());
    }

    /**
     * 商家待评价列表（购买 + 退货），联合分页
     */

    /**待评价**/
    @Override
    public IPage<BuyerReviewPendingVO> listPendingBuyerReviews(Long merchantId, Integer type, Integer page, Integer size) {
        int p = page == null || page < 1 ? 1 : page;
        int s = size == null || size < 1 ? 10 : Math.min(size, 50);
        int total = 0;
        if (type == null || type == 1) {
            total += buyerReviewMapper.countPendingPurchase(merchantId);
        }
        if (type == null || type == 2) {
            total += buyerReviewMapper.countPendingReturn(merchantId);
        }
        List<BuyerReviewPendingVO> records = total == 0
                ? new ArrayList<>()
                : buyerReviewMapper.listPending(merchantId, type, (p - 1) * s, s);
        Page<BuyerReviewPendingVO> result = new Page<>(p, s, total);
        result.setRecords(records);
        return result;
    }

    /**
     * 商家已评价分组列表：按订单或按买家
     */

    /**已评价分组**/
    @Override
    public IPage<BuyerReviewGroupVO> listMerchantBuyerReviewGroups(Long merchantId, String groupBy,
                                                                   Integer type, String keyword,
                                                                   Integer page, Integer size) {
        int p = page == null || page < 1 ? 1 : page;
        int s = size == null || size < 1 ? 10 : Math.min(size, 50);
        int offset = (p - 1) * s;
        String kw = StrUtil.isBlank(keyword) ? null : keyword.trim();
        boolean byBuyer = "buyer".equalsIgnoreCase(groupBy);
        long total = byBuyer
                ? buyerReviewMapper.countReviewedUsers(merchantId, type, kw)
                : buyerReviewMapper.countReviewedOrders(merchantId, type, kw);
        List<BuyerReviewGroupVO> groups = new ArrayList<>();
        if (total > 0) {
            List<Long> ids = byBuyer
                    ? buyerReviewMapper.pageReviewedUserIds(merchantId, type, kw, offset, s)
                    : buyerReviewMapper.pageReviewedOrderIds(merchantId, type, kw, offset, s);
            if (!ids.isEmpty()) {
                List<BuyerReviewItemVO> items = byBuyer
                        ? buyerReviewMapper.listItemsByUsers(merchantId, ids, type)
                        : buyerReviewMapper.listItemsByOrders(merchantId, ids, type);
                groups = byBuyer ? buildBuyerGroups(ids, items) : buildOrderGroups(ids, items);
            }
        }
        Page<BuyerReviewGroupVO> result = new Page<>(p, s, total);
        result.setRecords(groups);
        return result;
    }

    /** 按订单分组：保持分页顺序，组内评价按提交时间倒序 */
    private List<BuyerReviewGroupVO> buildOrderGroups(List<Long> orderIds, List<BuyerReviewItemVO> items) {
        Map<Long, List<BuyerReviewItemVO>> byOrder = new LinkedHashMap<>();
        for (Long id : orderIds) {
            byOrder.put(id, new ArrayList<>());
        }
        for (BuyerReviewItemVO item : items) {
            byOrder.computeIfAbsent(item.getOrderId(), k -> new ArrayList<>()).add(item);
        }
        List<BuyerReviewGroupVO> groups = new ArrayList<>();
        for (Map.Entry<Long, List<BuyerReviewItemVO>> entry : byOrder.entrySet()) {
            List<BuyerReviewItemVO> list = entry.getValue();
            if (list.isEmpty()) {
                continue;
            }
            BuyerReviewItemVO first = list.get(0);
            BuyerReviewGroupVO group = new BuyerReviewGroupVO();
            group.setGroupId(entry.getKey());
            group.setOrderId(entry.getKey());
            group.setOrderNo(first.getOrderNo());
            group.setOrderTime(first.getOrderTime());
            group.setUserId(first.getUserId());
            group.setUserNickname(first.getUserNickname());
            group.setUserAvatar(first.getUserAvatar());
            group.setBuyerGoodRate(first.getBuyerGoodRate());
            group.setReviewCount(list.size());
            group.setAvgRating(avgOf(list));
            group.setLastTime(list.get(0).getCreateTime());
            group.setItems(list);
            groups.add(group);
        }
        return groups;
    }

    /** 按买家分组：统计本店给该买家的评价条数、平均星级、涉及订单数与最近评价 */
    private List<BuyerReviewGroupVO> buildBuyerGroups(List<Long> userIds, List<BuyerReviewItemVO> items) {
        Map<Long, List<BuyerReviewItemVO>> byUser = new LinkedHashMap<>();
        for (Long id : userIds) {
            byUser.put(id, new ArrayList<>());
        }
        for (BuyerReviewItemVO item : items) {
            byUser.computeIfAbsent(item.getUserId(), k -> new ArrayList<>()).add(item);
        }
        List<BuyerReviewGroupVO> groups = new ArrayList<>();
        for (Map.Entry<Long, List<BuyerReviewItemVO>> entry : byUser.entrySet()) {
            List<BuyerReviewItemVO> list = entry.getValue();
            if (list.isEmpty()) {
                continue;
            }
            BuyerReviewItemVO first = list.get(0);
            BuyerReviewGroupVO group = new BuyerReviewGroupVO();
            group.setGroupId(entry.getKey());
            group.setUserId(entry.getKey());
            group.setUserNickname(first.getUserNickname());
            group.setUserAvatar(first.getUserAvatar());
            group.setBuyerGoodRate(first.getBuyerGoodRate());
            group.setReviewCount(list.size());
            group.setAvgRating(avgOf(list));
            group.setOrderCount((int) list.stream().map(BuyerReviewItemVO::getOrderId).filter(Objects::nonNull).distinct().count());
            group.setLastTime(list.get(0).getCreateTime());
            group.setItems(list);
            groups.add(group);
        }
        return groups;
    }

    private BigDecimal avgOf(List<BuyerReviewItemVO> items) {
        int sum = items.stream().mapToInt(BuyerReviewItemVO::getRating).sum();
        return new BigDecimal(sum)
                .divide(new BigDecimal(items.size()), 2, RoundingMode.HALF_UP);
    }

    /**
     * 商家端买家评价统计：待评购买、待评退货、已评条数、平均星级
     */
    @Override
    public BuyerReviewStatsVO buyerReviewStats(Long merchantId) {
        BuyerReviewStatsVO vo = new BuyerReviewStatsVO();
        vo.setPendingPurchase(buyerReviewMapper.countPendingPurchase(merchantId));
        vo.setPendingReturn(buyerReviewMapper.countPendingReturn(merchantId));
        vo.setReviewedCount(buyerReviewMapper.countReviewed(merchantId));
        BigDecimal avg = buyerReviewMapper.avgReviewedRating(merchantId);
        vo.setAvgRating(avg == null ? null : avg.setScale(2, RoundingMode.HALF_UP));
        return vo;
    }

    /**
     * 用户端：商家对我的评价
     */

    /**用户收到的评价**/
    @Override
    public IPage<MyReceivedBuyerReviewVO> listMyReceivedBuyerReviews(Long userId, Integer page, Integer size) {
        Page<MyReceivedBuyerReviewVO> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        return buyerReviewMapper.pageMyReceived(pageObj, userId);
    }

    /**
     * 用户端：买家信用汇总（好评率、评价条数、好评条数、是否样本较少）
     */

    /**信⽤汇总**/
    @Override
    public BuyerReviewSummaryVO buyerReviewSummary(Long userId) {
        Map<String, Object> stat = buyerReviewMapper.statByUser(userId);
        int count = toInt(stat == null ? null : stat.get("cnt"));
        int total = toInt(stat == null ? null : stat.get("total"));
        int goodCount = toInt(stat == null ? null : stat.get("goodCount"));
        BuyerReviewSummaryVO vo = new BuyerReviewSummaryVO();
        vo.setReviewCount(count);
        vo.setGoodCount(goodCount);
        vo.setBuyerGoodRate(calcGoodRate(count, total));
        vo.setLowSample(count > 0 && count < 3);
        return vo;
    }

    private int toInt(Object value) {
        return value == null ? 0 : ((Number) value).intValue();
    }

    /**商品详情/店铺⻚使⽤**/

    /**
     * 按商品查询评价（公开），批量取评价人信息，避免逐条查询
     */
    @Override
    public IPage<ProductReviewVO> listProductReviews(Long productId, Integer page, Integer size) {
        Page<ProductReview> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        IPage<ProductReview> reviewPage = productReviewMapper.selectPage(pageObj,
                new LambdaQueryWrapper<ProductReview>()
                        .eq(ProductReview::getProductId, productId)
                        .orderByDesc(ProductReview::getId));
        List<ProductReview> records = reviewPage.getRecords();
        // 批量取评价人昵称/头像
        Map<Long, User> userMap = loadUserMap(records.stream()
                .map(ProductReview::getUserId).collect(Collectors.toSet()));
        Page<ProductReviewVO> voPage = new Page<>(reviewPage.getCurrent(), reviewPage.getSize(), reviewPage.getTotal());
        voPage.setRecords(records.stream()
                .map(review -> toReviewVO(review.getId(), review.getUserId(), review.getRating(),
                        review.getContent(), review.getCreateTime(), userMap))
                .collect(Collectors.toList()));
        return voPage;
    }

    /**
     * 查询当前用户写过的评价，批量补商品名与商家信息，避免 N+1
     */
    @Override
    public IPage<MyReviewVO> listMyReviews(Long userId, Integer page, Integer size) {
        Page<ProductReview> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        IPage<ProductReview> reviewPage = productReviewMapper.selectPage(pageObj,
                new LambdaQueryWrapper<ProductReview>()
                        .eq(ProductReview::getUserId, userId)
                        .orderByDesc(ProductReview::getId));
        List<ProductReview> records = reviewPage.getRecords();

        Map<Long, OrderItem> itemMap = new HashMap<>();
        Map<Long, Merchant> merchantMap = new HashMap<>();
        Map<Long, Order> orderMap = new HashMap<>();
        Map<Long, String> coverMap = new HashMap<>();
        if (!records.isEmpty()) {
            Set<Long> itemIds = records.stream().map(ProductReview::getOrderItemId)
                    .filter(Objects::nonNull).collect(Collectors.toSet());
            if (!itemIds.isEmpty()) {
                for (OrderItem item : orderItemMapper.selectBatchIds(itemIds)) {
                    itemMap.put(item.getId(), item);
                }
            }
            Set<Long> merchantIds = itemMap.values().stream()
                    .map(OrderItem::getMerchantId).collect(Collectors.toSet());
            if (!merchantIds.isEmpty()) {
                for (Merchant merchant : merchantMapper.selectBatchIds(merchantIds)) {
                    merchantMap.put(merchant.getId(), merchant);
                }
            }
            // 关联订单：用于在“我的评价”里显示“哪一次下单”
            Set<Long> orderIds = itemMap.values().stream()
                    .map(OrderItem::getOrderId).collect(Collectors.toSet());
            if (!orderIds.isEmpty()) {
                for (Order order : orderMapper.selectBatchIds(orderIds)) {
                    orderMap.put(order.getId(), order);
                }
            }
            // 历史订单明细的图片快照可能为空，读取时兜底取商品当前首图（不回填历史数据）
            Set<Long> missingProductIds = itemMap.values().stream()
                    .filter(i -> StrUtil.isBlank(i.getProductImage()))
                    .map(OrderItem::getProductId).collect(Collectors.toSet());
            if (!missingProductIds.isEmpty()) {
                productImageMapper.selectList(new LambdaQueryWrapper<ProductImage>()
                                .in(ProductImage::getProductId, missingProductIds)
                                .orderByAsc(ProductImage::getSortOrder)
                                .orderByAsc(ProductImage::getId))
                        .forEach(img -> coverMap.putIfAbsent(img.getProductId(), img.getImageUrl()));
            }
        }

        Page<MyReviewVO> voPage = new Page<>(reviewPage.getCurrent(), reviewPage.getSize(), reviewPage.getTotal());
        voPage.setRecords(records.stream().map(review -> {
            MyReviewVO vo = new MyReviewVO();
            vo.setId(review.getId());
            vo.setProductId(review.getProductId());
            OrderItem item = itemMap.get(review.getOrderItemId());
            if (item != null) {
                vo.setProductName(item.getProductName());
                vo.setMerchantId(item.getMerchantId());
                vo.setOrderId(item.getOrderId());
                Order order = orderMap.get(item.getOrderId());
                if (order != null) {
                    vo.setOrderNo(order.getOrderNo());
                }
                String image = item.getProductImage();
                if (StrUtil.isBlank(image)) {
                    image = coverMap.get(item.getProductId());
                }
                vo.setProductImage(image);
                Merchant merchant = merchantMap.get(item.getMerchantId());
                if (merchant != null) {
                    vo.setShopName(merchant.getShopName());
                    vo.setMerchantName(merchant.getName());
                }
            }
            // 历史数据缺少明细时的兜底，保证列表不出现空白
            if (vo.getProductName() == null) {
                vo.setProductName("商品#" + review.getProductId());
            }
            vo.setRating(review.getRating());
            vo.setContent(review.getContent() == null ? "" : review.getContent());
            vo.setCreateTime(review.getCreateTime());
            return vo;
        }).collect(Collectors.toList()));
        return voPage;
    }

    /**
     * 修改自己写的商品评价
     * 只更新评分与内容，商品/订单明细/评价人保持原值；评分变化后同步重算商品好评率
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateProductReview(Long userId, Long reviewId, ReviewDTO dto) {
        ProductReview review = productReviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        // 仅评价本人可改，越权直接 403
        if (!review.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        review.setContent(dto.getContent());
        review.setRating(dto.getRating());
        productReviewMapper.updateById(review);
        // 好评率存在 product.good_rate 字段，评分变化后必须重算
        refreshProductGoodRate(review.getProductId());
        log.info("用户 [{}] 修改商品评价 [{}]，星级 {}", userId, reviewId, dto.getRating());
    }

    /**
     * 查询当前用户写过的商家评价，批量补商家信息，避免 N+1
     */
    @Override
    public IPage<MyMerchantReviewVO> listMyMerchantReviews(Long userId, Integer page, Integer size) {
        Page<MerchantReview> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        IPage<MerchantReview> reviewPage = merchantReviewMapper.selectPage(pageObj,
                new LambdaQueryWrapper<MerchantReview>()
                        .eq(MerchantReview::getUserId, userId)
                        .orderByDesc(MerchantReview::getId));
        List<MerchantReview> records = reviewPage.getRecords();

        Map<Long, Merchant> merchantMap = new HashMap<>();
        Map<Long, Order> orderMap = new HashMap<>();
        if (!records.isEmpty()) {
            Set<Long> merchantIds = records.stream().map(MerchantReview::getMerchantId).collect(Collectors.toSet());
            for (Merchant merchant : merchantMapper.selectBatchIds(merchantIds)) {
                merchantMap.put(merchant.getId(), merchant);
            }
            Set<Long> orderIds = records.stream().map(MerchantReview::getOrderId)
                    .filter(Objects::nonNull).collect(Collectors.toSet());
            if (!orderIds.isEmpty()) {
                for (Order order : orderMapper.selectBatchIds(orderIds)) {
                    orderMap.put(order.getId(), order);
                }
            }
        }

        Page<MyMerchantReviewVO> voPage = new Page<>(reviewPage.getCurrent(), reviewPage.getSize(), reviewPage.getTotal());
        voPage.setRecords(records.stream().map(review -> {
            MyMerchantReviewVO vo = new MyMerchantReviewVO();
            vo.setId(review.getId());
            vo.setMerchantId(review.getMerchantId());
            vo.setOrderId(review.getOrderId());
            Order order = orderMap.get(review.getOrderId());
            if (order != null) {
                vo.setOrderNo(order.getOrderNo());
            }
            Merchant merchant = merchantMap.get(review.getMerchantId());
            if (merchant != null) {
                vo.setShopName(merchant.getShopName());
                vo.setMerchantName(merchant.getName());
            }
            vo.setRating(review.getRating());
            vo.setContent(review.getContent() == null ? "" : review.getContent());
            vo.setCreateTime(review.getCreateTime());
            return vo;
        }).collect(Collectors.toList()));
        return voPage;
    }

    /**
     * 修改自己写的商家评价
     * 只更新评分与内容；商家评价不参与任何派生评分/等级计算，无需重算
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateMerchantReview(Long userId, Long reviewId, ReviewDTO dto) {
        MerchantReview review = merchantReviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        // 仅评价本人可改，越权直接 403
        if (!review.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        review.setContent(dto.getContent());
        review.setRating(dto.getRating());
        merchantReviewMapper.updateById(review);
        log.info("用户 [{}] 修改商家评价 [{}]，星级 {}", userId, reviewId, dto.getRating());
    }

    /**
     * 按商家查询收到的评价（公开），批量取评价人信息，避免逐条查询
     */
    @Override
    public IPage<ProductReviewVO> listMerchantReviews(Long merchantId, Integer page, Integer size) {
        Page<MerchantReview> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        IPage<MerchantReview> reviewPage = merchantReviewMapper.selectPage(pageObj,
                new LambdaQueryWrapper<MerchantReview>()
                        .eq(MerchantReview::getMerchantId, merchantId)
                        .orderByDesc(MerchantReview::getId));
        List<MerchantReview> records = reviewPage.getRecords();
        Map<Long, User> userMap = loadUserMap(records.stream()
                .map(MerchantReview::getUserId).collect(Collectors.toSet()));

        Page<ProductReviewVO> voPage = new Page<>(reviewPage.getCurrent(), reviewPage.getSize(), reviewPage.getTotal());
        voPage.setRecords(records.stream()
                .map(review -> toReviewVO(review.getId(), review.getUserId(), review.getRating(),
                        review.getContent(), review.getCreateTime(), userMap))
                .collect(Collectors.toList()));
        return voPage;
    }

    /** 批量取评价人，避免逐条查询 */
    private Map<Long, User> loadUserMap(Set<Long> userIds) {
        Map<Long, User> userMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            for (User user : userMapper.selectBatchIds(userIds)) {
                userMap.put(user.getId(), user);
            }
        }
        return userMap;
    }

    /** 评价展示对象：补齐评价人昵称/头像，空内容兜底为空串 */
    private ProductReviewVO toReviewVO(Long id, Long userId, Integer rating, String content,
                                       LocalDateTime createTime, Map<Long, User> userMap) {
        ProductReviewVO vo = new ProductReviewVO();
        vo.setId(id);
        vo.setUserId(userId);
        User user = userMap.get(userId);
        if (user != null) {
            String nickname = user.getName();
            if (nickname == null || nickname.trim().isEmpty()) {
                nickname = user.getUsername();
            }
            vo.setUserNickname(nickname);
            vo.setUserAvatar(user.getAvatar());
        } else {
            // 用户已注销时的兜底
            vo.setUserNickname("已注销用户");
        }
        vo.setRating(rating);
        vo.setContent(content == null ? "" : content);
        vo.setCreateTime(createTime);
        return vo;
    }

    /**
     * 重新计算商品好评率：平均星级 / 5 * 100，保留2位
     */
    private void refreshProductGoodRate(Long productId) {
        List<ProductReview> reviews = productReviewMapper.selectList(new LambdaQueryWrapper<ProductReview>()
                .eq(ProductReview::getProductId, productId));
        BigDecimal goodRate = calcGoodRate(reviews.size(), sumRating(reviews));
        Product product = productMapper.selectById(productId);
        if (product != null) {
            product.setGoodRate(goodRate);
            productMapper.updateById(product);
        }
    }

    /**
     * 重新计算买家商家好评率：聚合 SQL 取平均星级 / 5 * 100，保留2位
     */
    private void refreshBuyerGoodRate(Long userId) {
        Map<String, Object> stat = buyerReviewMapper.statByUser(userId);
        int count = toInt(stat == null ? null : stat.get("cnt"));
        int total = toInt(stat == null ? null : stat.get("total"));
        BigDecimal goodRate = calcGoodRate(count, total);
        User user = userMapper.selectById(userId);
        if (user != null) {
            user.setBuyerGoodRate(goodRate);
            userMapper.updateById(user);
        }
    }

    private int sumRating(List<ProductReview> reviews) {
        return reviews.stream().mapToInt(ProductReview::getRating).sum();
    }

    /** 好评率 = 平均星级 / 5 * 100 */
    private BigDecimal calcGoodRate(int count, int ratingSum) {
        if (count == 0) {
            return new BigDecimal("100.00");
        }
        return new BigDecimal(ratingSum)
                .divide(new BigDecimal(count), 4, RoundingMode.HALF_UP)
                .divide(new BigDecimal("5"), 4, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"))
                .setScale(2, RoundingMode.HALF_UP);
    }
}
