package com.campus.market.service;

import com.campus.market.dto.CartAddDTO;
import com.campus.market.dto.CartItemVO;

import java.util.List;

/**
 * 购物车服务接口
 */
public interface CartService {

    /**
     * 加入购物车（已存在则累加数量）
     */
    void addToCart(Long userId, CartAddDTO dto);

    /**
     * 查看购物车列表（含商品摘要）
     */
    List<CartItemVO> listCart(Long userId);

    /**
     * 修改购物车项数量
     */
    void updateQuantity(Long userId, Long cartItemId, Integer quantity);

    /**
     * 删除购物车项
     */
    void removeFromCart(Long userId, Long cartItemId);

    /**
     * 清空购物车
     */
    void clearCart(Long userId);
}
