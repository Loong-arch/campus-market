package com.campus.market.controller;

import com.campus.market.common.Result;
import com.campus.market.dto.CartAddDTO;
import com.campus.market.dto.CartItemVO;
import com.campus.market.service.CartService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

/**
 * 购物车接口（需用户登录）
 */
@RestController
@RequestMapping("/api/cart")
public class CartController {

    @Resource
    private CartService cartService;

    /**
     * 加入购物车
     */
    @PostMapping
    public Result<Void> add(@RequestAttribute("userId") Long userId, @Valid @RequestBody CartAddDTO dto) {
        cartService.addToCart(userId, dto);
        return Result.success();
    }

    /**
     * 查看购物车列表
     */
    @GetMapping
    public Result<List<CartItemVO>> list(@RequestAttribute("userId") Long userId) {
        return Result.success(cartService.listCart(userId));
    }

    /**
     * 修改购物车项数量
     */
    @PutMapping("/{id}")
    public Result<Void> update(@RequestAttribute("userId") Long userId,
                               @PathVariable("id") Long cartItemId,
                               @RequestParam("quantity") Integer quantity) {
        cartService.updateQuantity(userId, cartItemId, quantity);
        return Result.success();
    }

    /**
     * 删除购物车项
     */
    @DeleteMapping("/{id}")
    public Result<Void> remove(@RequestAttribute("userId") Long userId,
                               @PathVariable("id") Long cartItemId) {
        cartService.removeFromCart(userId, cartItemId);
        return Result.success();
    }

    /**
     * 清空购物车
     */
    @DeleteMapping
    public Result<Void> clear(@RequestAttribute("userId") Long userId) {
        cartService.clearCart(userId);
        return Result.success();
    }
}
