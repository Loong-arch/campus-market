package com.campus.market.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.market.common.BusinessException;
import com.campus.market.dto.CartAddDTO;
import com.campus.market.dto.CartItemVO;
import com.campus.market.dto.BuyerBlockStatusVO;
import com.campus.market.entity.CartItem;
import com.campus.market.entity.Merchant;
import com.campus.market.entity.Product;
import com.campus.market.entity.ProductImage;
import com.campus.market.mapper.CartItemMapper;
import com.campus.market.mapper.MerchantMapper;
import com.campus.market.mapper.ProductImageMapper;
import com.campus.market.mapper.ProductMapper;
import com.campus.market.service.CartService;
import com.campus.market.service.BuyerBlacklistService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 购物车服务实现
 */
@Slf4j
@Service
public class CartServiceImpl implements CartService {

    /** 商品已发布状态 */
    private static final int STATUS_PUBLISHED = 2;

    @Resource
    private CartItemMapper cartItemMapper;

    @Resource
    private ProductMapper productMapper;

    @Resource
    private ProductImageMapper productImageMapper;

    @Resource
    private MerchantMapper merchantMapper;

    @Resource
    private BuyerBlacklistService blacklistService;

    /**加购；同商品已存在则累加数量；校验商品已发布且库存 > 0**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addToCart(Long userId, CartAddDTO dto) {
        // 0. 校验账号状态（封禁后旧 token 也不能再购买）
        blacklistService.assertUserActive(userId);
        // 1. 校验商品存在且已发布
        Product product = productMapper.selectById(dto.getProductId());
        if (product == null || product.getStatus() != STATUS_PUBLISHED) {
            throw new BusinessException("商品不存在或未上架");
        }
        // 2. 店铺暂停营业期间不可新增购物车商品
        Merchant merchant = merchantMapper.selectById(product.getMerchantId());
        if (merchant != null && Integer.valueOf(1).equals(merchant.getShopClosed())) {
            throw new BusinessException("店铺暂停营业，暂不能加入购物车");
        }
        // 3. 平台级/商家级黑名单拦截
        blacklistService.assertCanBuy(userId, java.util.Collections.singletonList(product.getMerchantId()));
        // 4. 已存在则累加数量，否则新增
        CartItem existing = cartItemMapper.selectOne(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getUserId, userId)
                .eq(CartItem::getProductId, dto.getProductId()));
        if (existing != null) {
            int newQuantity = existing.getQuantity() + dto.getQuantity();
            // 累加后不能超过库存
            if (newQuantity > product.getStock()) {
                throw new BusinessException("超出商品库存");
            }
            existing.setQuantity(newQuantity);
            cartItemMapper.updateById(existing);
        } else {
            if (dto.getQuantity() > product.getStock()) {
                throw new BusinessException("超出商品库存");
            }
            CartItem item = new CartItem();
            item.setUserId(userId);
            item.setProductId(dto.getProductId());
            item.setQuantity(dto.getQuantity());
            cartItemMapper.insert(item);
        }
    }

    /**返回 CartItemVO（购物⻋ + 商品图/价/库存摘要）**/
    @Override
    public List<CartItemVO> listCart(Long userId) {
        List<CartItem> items = cartItemMapper.selectList(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getUserId, userId)
                .orderByDesc(CartItem::getCreateTime));
        List<CartItemVO> result = new ArrayList<>();
        if (items.isEmpty()) {
            return result;
        }
        // 先批量取商品与商家，避免逐条查询
        Map<Long, Product> productMap = new HashMap<>();
        for (CartItem item : items) {
            Product product = productMapper.selectById(item.getProductId());
            if (product != null) {
                productMap.put(product.getId(), product);
            }
        }
        Map<Long, Merchant> merchantMap = new HashMap<>();
        List<Long> merchantIds = productMap.values().stream()
                .map(Product::getMerchantId).distinct().collect(java.util.stream.Collectors.toList());
        if (!merchantIds.isEmpty()) {
            for (Merchant merchant : merchantMapper.selectBatchIds(merchantIds)) {
                merchantMap.put(merchant.getId(), merchant);
            }
        }
        BuyerBlockStatusVO blockStatus = blacklistService.blockStatus(userId);

        for (CartItem item : items) {
            Product product = productMap.get(item.getProductId());
            // 商品已被删除则不展示
            if (product == null) {
                continue;
            }
            CartItemVO vo = new CartItemVO();
            vo.setCartItemId(item.getId());
            vo.setProductId(product.getId());
            vo.setProductName(product.getName());
            vo.setPrice(product.getDiscountPrice());
            vo.setQuantity(item.getQuantity());
            vo.setStock(product.getStock());
            vo.setMerchantId(product.getMerchantId());
            // 失效标记：商品已下架、店铺暂停营业或被拉黑，前端置灰并提示
            boolean invalid = product.getStatus() == null || product.getStatus() != STATUS_PUBLISHED;
            String reason = invalid ? "商品已下架" : null;
            Merchant merchant = merchantMap.get(product.getMerchantId());
            if (!invalid && merchant != null && Integer.valueOf(1).equals(merchant.getShopClosed())) {
                invalid = true;
                reason = "店铺暂停营业";
            }
            if (!invalid && Boolean.TRUE.equals(blockStatus.getPlatformBlocked())) {
                invalid = true;
                reason = "平台已限制购买";
            }
            if (!invalid && blockStatus.getBlockedMerchantIds().contains(product.getMerchantId())) {
                invalid = true;
                reason = "该商家已限制你购买";
            }
            vo.setInvalid(invalid);
            vo.setInvalidReason(reason);
            // 查询商品主图（第一张）
            ProductImage image = productImageMapper.selectOne(new LambdaQueryWrapper<ProductImage>()
                    .eq(ProductImage::getProductId, product.getId())
                    .orderByAsc(ProductImage::getSortOrder)
                    .last("LIMIT 1"));
            vo.setProductImage(image != null ? image.getImageUrl() : null);
            result.add(vo);
        }
        return result;
    }

    /**修改数量，校验归属**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateQuantity(Long userId, Long cartItemId, Integer quantity) {
        CartItem item = cartItemMapper.selectById(cartItemId);
        // 校验购物车项归属
        if (item == null || !item.getUserId().equals(userId)) {
            throw new BusinessException("购物车项不存在");
        }
        if (quantity == null || quantity < 1) {
            throw new BusinessException("数量至少为1");
        }
        // 校验库存
        Product product = productMapper.selectById(item.getProductId());
        if (product != null && quantity > product.getStock()) {
            throw new BusinessException("超出商品库存");
        }
        item.setQuantity(quantity);
        cartItemMapper.updateById(item);
    }

    /**删除⼀项**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeFromCart(Long userId, Long cartItemId) {
        CartItem item = cartItemMapper.selectById(cartItemId);
        if (item == null || !item.getUserId().equals(userId)) {
            throw new BusinessException("购物车项不存在");
        }
        cartItemMapper.deleteById(cartItemId);
    }

    /**清空（下单成功后由 OrderService 调⽤）**/
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void clearCart(Long userId) {
        cartItemMapper.delete(new LambdaQueryWrapper<CartItem>().eq(CartItem::getUserId, userId));
    }
}
