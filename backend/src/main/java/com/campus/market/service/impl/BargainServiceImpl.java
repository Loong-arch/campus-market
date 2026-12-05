package com.campus.market.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.market.common.BusinessException;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.BargainCreateDTO;
import com.campus.market.dto.BargainVO;
import com.campus.market.entity.Bargain;
import com.campus.market.entity.Merchant;
import com.campus.market.entity.Product;
import com.campus.market.entity.ProductImage;
import com.campus.market.entity.User;
import com.campus.market.mapper.BargainMapper;
import com.campus.market.mapper.MerchantMapper;
import com.campus.market.mapper.ProductImageMapper;
import com.campus.market.mapper.ProductMapper;
import com.campus.market.mapper.UserMapper;
import com.campus.market.service.BargainService;
import com.campus.market.service.OrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 商品议价服务实现
 * 状态：0待回应 / 1已接受 / 2已拒绝 / 3已过期 / 4已下单
 * 过期采用懒判定（查询/操作时按 expire_time 置为过期），不引入定时任务
 */
@Slf4j
@Service
public class BargainServiceImpl implements BargainService {

    private static final int STATUS_PENDING = 0;
    private static final int STATUS_ACCEPTED = 1;
    private static final int STATUS_REJECTED = 2;
    private static final int STATUS_EXPIRED = 3;
    private static final int STATUS_ORDERED = 4;

    /** 待回应有效期：3天 */
    private static final int PENDING_VALID_DAYS = 3;
    /** 已接受后下单有效期：24小时 */
    private static final int ACCEPTED_VALID_HOURS = 24;

    @Resource
    private BargainMapper bargainMapper;

    @Resource
    private ProductMapper productMapper;

    @Resource
    private ProductImageMapper productImageMapper;

    @Resource
    private UserMapper userMapper;

    @Resource
    private MerchantMapper merchantMapper;

    @Resource
    private OrderService orderService;

    @Resource
    private com.campus.market.service.BuyerBlacklistService blacklistService;

    /**买家对允许议价的商品出价，3 天有效期**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(Long userId, BargainCreateDTO dto) {
        // 账号状态与黑名单校验：被封禁/拉黑的买家不能出价
        blacklistService.assertUserActive(userId);
        Product product = productMapper.selectById(dto.getProductId());
        if (product == null || product.getStatus() == null || product.getStatus() != 2) {
            throw new BusinessException("商品不存在或已下架");
        }
        // 店铺暂停营业期间不接受新的议价
        Merchant merchant = merchantMapper.selectById(product.getMerchantId());
        if (merchant != null && Integer.valueOf(1).equals(merchant.getShopClosed())) {
            throw new BusinessException("店铺暂停营业，商品暂不可议价");
        }
        blacklistService.assertCanBuy(userId, java.util.Collections.singletonList(product.getMerchantId()));
        if (product.getAllowBargain() == null || product.getAllowBargain() != 1) {
            throw new BusinessException("该商品不支持议价");
        }
        if (product.getStock() == null || product.getStock() < 1) {
            throw new BusinessException("商品库存不足，暂不可议价");
        }
        BigDecimal offer = dto.getOfferPrice();
        if (offer == null || offer.compareTo(new BigDecimal("0.01")) < 0) {
            throw new BusinessException("出价不能低于0.01元");
        }
        if (offer.compareTo(product.getDiscountPrice()) >= 0) {
            throw new BusinessException("出价需低于当前售价 ￥" + product.getDiscountPrice());
        }

        LocalDateTime now = LocalDateTime.now();
        // 先把该商品下已过期的报价置为过期，避免过期报价阻塞再次出价
        bargainMapper.update(null, new LambdaUpdateWrapper<Bargain>()
                .set(Bargain::getStatus, STATUS_EXPIRED)
                .eq(Bargain::getBuyerId, userId)
                .eq(Bargain::getProductId, product.getId())
                .in(Bargain::getStatus, STATUS_PENDING, STATUS_ACCEPTED)
                .lt(Bargain::getExpireTime, now));
        // 同一商品存在进行中的报价时不允许重复出价
        Long running = bargainMapper.selectCount(new LambdaQueryWrapper<Bargain>()
                .eq(Bargain::getBuyerId, userId)
                .eq(Bargain::getProductId, product.getId())
                .in(Bargain::getStatus, STATUS_PENDING, STATUS_ACCEPTED));
        if (running != null && running > 0) {
            throw new BusinessException("你已有一条进行中的报价，请勿重复出价");
        }

        Bargain bargain = new Bargain();
        bargain.setProductId(product.getId());
        bargain.setMerchantId(product.getMerchantId());
        bargain.setBuyerId(userId);
        bargain.setOriginalPrice(product.getDiscountPrice());
        bargain.setOfferPrice(offer);
        bargain.setStatus(STATUS_PENDING);
        bargain.setBuyerMessage(dto.getBuyerMessage());
        bargain.setExpireTime(now.plusDays(PENDING_VALID_DAYS));
        bargain.setCreateTime(now);
        bargain.setUpdateTime(now);
        bargain.setDeleted(0);
        bargainMapper.insert(bargain);
        log.info("用户 [{}] 对商品 [{}] 出价 {}，报价ID {}", userId, product.getId(), offer, bargain.getId());
        return bargain.getId();
    }

    /**我的议价**/
    @Override
    public IPage<BargainVO> listMine(Long userId, Integer status, Integer page, Integer size) {
        expireOverdue(userId, null);
        Page<Bargain> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        IPage<Bargain> bargainPage = bargainMapper.selectPage(pageObj,
                new LambdaQueryWrapper<Bargain>()
                        .eq(Bargain::getBuyerId, userId)
                        .eq(status != null, Bargain::getStatus, status)
                        .orderByDesc(Bargain::getId));
        return toVOPage(bargainPage);
    }

    /**商家收到的议价**/
    @Override
    public IPage<BargainVO> listMerchant(Long merchantId, Integer status, Integer page, Integer size) {
        expireOverdue(null, merchantId);
        Page<Bargain> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        IPage<Bargain> bargainPage = bargainMapper.selectPage(pageObj,
                new LambdaQueryWrapper<Bargain>()
                        .eq(Bargain::getMerchantId, merchantId)
                        .eq(status != null, Bargain::getStatus, status)
                        .orderByDesc(Bargain::getId));
        return toVOPage(bargainPage);
    }

    /**接受：条件更新 WHERE status=0 抢占状态 → 固化成交价 →24 ⼩时下单期限**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void accept(Long merchantId, Long id, String replyMessage) {
        Bargain bargain = getOwnedByMerchant(merchantId, id);
        if (bargain.getStatus() != STATUS_PENDING) {
            throw new BusinessException(statusText(bargain.getStatus()));
        }
        // 接受前校验商品仍可议价、仍在售
        Product product = productMapper.selectById(bargain.getProductId());
        if (product == null || product.getStatus() == null || product.getStatus() != 2) {
            throw new BusinessException("商品已下架，无法接受该报价");
        }
        // 店铺暂停营业期间不再接受报价，避免关店期间产生新交易
        Merchant merchant = merchantMapper.selectById(product.getMerchantId());
        if (merchant != null && Integer.valueOf(1).equals(merchant.getShopClosed())) {
            throw new BusinessException("店铺暂停营业，暂不能接受报价");
        }
        if (product.getAllowBargain() == null || product.getAllowBargain() != 1) {
            throw new BusinessException("商品已关闭议价，无法接受该报价");
        }
        // 买家被本店或平台拉黑时，不接受其历史报价
        com.campus.market.dto.BuyerBlockStatusVO block = blacklistService.blockStatus(bargain.getBuyerId());
        if (Boolean.TRUE.equals(block.getPlatformBlocked())) {
            throw new BusinessException("该买家已被平台限制购买，无法接受其报价");
        }
        if (block.getBlockedMerchantIds().contains(merchantId)) {
            throw new BusinessException("该买家已被你拉黑，无法接受其报价");
        }
        LocalDateTime now = LocalDateTime.now();
        // 条件更新：只有仍处于待回应且未过期时才接受成功，避免重复点击并发处理
        int rows = bargainMapper.update(null, new LambdaUpdateWrapper<Bargain>()
                .set(Bargain::getStatus, STATUS_ACCEPTED)
                .set(Bargain::getAgreedPrice, bargain.getOfferPrice())
                .set(Bargain::getReplyMessage, replyMessage)
                .set(Bargain::getReplyTime, now)
                .set(Bargain::getExpireTime, now.plusHours(ACCEPTED_VALID_HOURS))
                .eq(Bargain::getId, id)
                .eq(Bargain::getStatus, STATUS_PENDING)
                .gt(Bargain::getExpireTime, now));
        if (rows == 0) {
            throw new BusinessException("该报价已处理或已过期");
        }
        log.info("商家 [{}] 接受报价 [{}]，成交价 {}", merchantId, id, bargain.getOfferPrice());
    }

    /**拒绝**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long merchantId, Long id, String replyMessage) {
        Bargain bargain = getOwnedByMerchant(merchantId, id);
        if (bargain.getStatus() != STATUS_PENDING) {
            throw new BusinessException(statusText(bargain.getStatus()));
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = bargainMapper.update(null, new LambdaUpdateWrapper<Bargain>()
                .set(Bargain::getStatus, STATUS_REJECTED)
                .set(Bargain::getReplyMessage, replyMessage)
                .set(Bargain::getReplyTime, now)
                .eq(Bargain::getId, id)
                .eq(Bargain::getStatus, STATUS_PENDING)
                .gt(Bargain::getExpireTime, now));
        if (rows == 0) {
            throw new BusinessException("该报价已处理或已过期");
        }
        log.info("商家 [{}] 拒绝报价 [{}]", merchantId, id);
    }

    /**按成交价下单，转调 OrderService.placeBargainOrder**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long placeOrder(Long userId, Long id) {
        Bargain bargain = bargainMapper.selectById(id);
        if (bargain == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!bargain.getBuyerId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        if (bargain.getStatus() != STATUS_ACCEPTED) {
            throw new BusinessException(statusText(bargain.getStatus()));
        }
        // 按成交价下单前再次校验账号状态与黑名单
        blacklistService.assertUserActive(userId);
        blacklistService.assertCanBuy(userId, java.util.Collections.singletonList(bargain.getMerchantId()));
        LocalDateTime now = LocalDateTime.now();
        if (bargain.getExpireTime() == null || !bargain.getExpireTime().isAfter(now)) {
            bargainMapper.update(null, new LambdaUpdateWrapper<Bargain>()
                    .set(Bargain::getStatus, STATUS_EXPIRED)
                    .eq(Bargain::getId, id)
                    .eq(Bargain::getStatus, STATUS_ACCEPTED));
            throw new BusinessException("报价已过期，请重新议价");
        }
        // 先抢占报价（条件更新）：并发/重复提交时只有一次能成功，防止一次议价反复低价购买
        int rows = bargainMapper.update(null, new LambdaUpdateWrapper<Bargain>()
                .set(Bargain::getStatus, STATUS_ORDERED)
                .eq(Bargain::getId, id)
                .eq(Bargain::getBuyerId, userId)
                .eq(Bargain::getStatus, STATUS_ACCEPTED)
                .gt(Bargain::getExpireTime, now));
        if (rows == 0) {
            throw new BusinessException("报价状态已变化，请刷新后重试");
        }
        // 复用订单服务的扣款/扣库存/托管/积分逻辑；失败抛异常，整个事务回滚（报价恢复已接受）
        Long orderId = orderService.placeBargainOrder(userId, bargain.getProductId(), bargain.getAgreedPrice());
        bargainMapper.update(null, new LambdaUpdateWrapper<Bargain>()
                .set(Bargain::getOrderId, orderId)
                .eq(Bargain::getId, id));
        log.info("买家 [{}] 按议价 [{}] 下单成功，成交价 {}，订单ID {}",
                userId, id, bargain.getAgreedPrice(), orderId);
        return orderId;
    }

    /** 查询并校验商家归属，不存在 404、非本店 403 */
    private Bargain getOwnedByMerchant(Long merchantId, Long id) {
        Bargain bargain = bargainMapper.selectById(id);
        if (bargain == null) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        if (!bargain.getMerchantId().equals(merchantId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        return bargain;
    }

    /** 懒判定过期：把待回应/已接受但已超时的报价置为已过期 */
    private void expireOverdue(Long buyerId, Long merchantId) {
        LambdaUpdateWrapper<Bargain> wrapper = new LambdaUpdateWrapper<Bargain>()
                .set(Bargain::getStatus, STATUS_EXPIRED)
                .in(Bargain::getStatus, STATUS_PENDING, STATUS_ACCEPTED)
                .lt(Bargain::getExpireTime, LocalDateTime.now());
        if (buyerId != null) {
            wrapper.eq(Bargain::getBuyerId, buyerId);
        }
        if (merchantId != null) {
            wrapper.eq(Bargain::getMerchantId, merchantId);
        }
        bargainMapper.update(null, wrapper);
    }

    /** 组装展示对象：批量补商品、商家、买家信息，避免 N+1 */
    private IPage<BargainVO> toVOPage(IPage<Bargain> bargainPage) {
        List<Bargain> records = bargainPage.getRecords();
        Page<BargainVO> voPage = new Page<>(bargainPage.getCurrent(), bargainPage.getSize(), bargainPage.getTotal());
        if (records.isEmpty()) {
            voPage.setRecords(Collections.emptyList());
            return voPage;
        }

        Set<Long> productIds = records.stream().map(Bargain::getProductId).collect(Collectors.toSet());
        Set<Long> merchantIds = records.stream().map(Bargain::getMerchantId).collect(Collectors.toSet());
        Set<Long> buyerIds = records.stream().map(Bargain::getBuyerId).collect(Collectors.toSet());

        Map<Long, Product> productMap = productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(Product::getId, p -> p, (a, b) -> a));
        Map<Long, Merchant> merchantMap = merchantMapper.selectBatchIds(merchantIds).stream()
                .collect(Collectors.toMap(Merchant::getId, m -> m, (a, b) -> a));
        Map<Long, User> buyerMap = userMapper.selectBatchIds(buyerIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));

        Map<Long, String> coverMap = new HashMap<>();
        productImageMapper.selectList(new LambdaQueryWrapper<ProductImage>()
                        .in(ProductImage::getProductId, productIds)
                        .orderByAsc(ProductImage::getSortOrder)
                        .orderByAsc(ProductImage::getId))
                .forEach(img -> coverMap.putIfAbsent(img.getProductId(), img.getImageUrl()));

        voPage.setRecords(records.stream().map(bargain -> {
            BargainVO vo = new BargainVO();
            vo.setId(bargain.getId());
            vo.setProductId(bargain.getProductId());
            vo.setProductName(productMap.containsKey(bargain.getProductId())
                    ? productMap.get(bargain.getProductId()).getName() : "商品#" + bargain.getProductId());
            vo.setProductImage(coverMap.get(bargain.getProductId()));
            vo.setMerchantId(bargain.getMerchantId());
            Merchant merchant = merchantMap.get(bargain.getMerchantId());
            if (merchant != null) {
                vo.setShopName(merchant.getShopName());
                vo.setMerchantName(merchant.getName());
            }
            vo.setBuyerId(bargain.getBuyerId());
            User buyer = buyerMap.get(bargain.getBuyerId());
            if (buyer != null) {
                String nickname = buyer.getName();
                if (nickname == null || nickname.trim().isEmpty()) {
                    nickname = buyer.getUsername();
                }
                vo.setBuyerNickname(nickname);
            } else {
                vo.setBuyerNickname("匿名用户");
            }
            vo.setOriginalPrice(bargain.getOriginalPrice());
            vo.setOfferPrice(bargain.getOfferPrice());
            vo.setAgreedPrice(bargain.getAgreedPrice());
            vo.setStatus(bargain.getStatus());
            vo.setBuyerMessage(bargain.getBuyerMessage());
            vo.setReplyMessage(bargain.getReplyMessage());
            vo.setOrderId(bargain.getOrderId());
            vo.setCreateTime(bargain.getCreateTime());
            vo.setReplyTime(bargain.getReplyTime());
            vo.setExpireTime(bargain.getExpireTime());
            return vo;
        }).collect(Collectors.toList()));
        return voPage;
    }

    /** 状态对应的提示语，用于非法状态下的明确报错 */
    private String statusText(Integer status) {
        if (status == null) {
            return "报价状态异常";
        }
        switch (status) {
            case STATUS_PENDING:
                return "商家尚未回应，请等待";
            case STATUS_ACCEPTED:
                return "该报价已接受，可直接下单";
            case STATUS_REJECTED:
                return "商家已拒绝该报价";
            case STATUS_EXPIRED:
                return "报价已过期，请重新议价";
            case STATUS_ORDERED:
                return "该报价已下单，请勿重复购买";
            default:
                return "报价状态异常";
        }
    }
}
