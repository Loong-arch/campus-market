package com.campus.market.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.common.Result;
import com.campus.market.dto.ProductReviewVO;
import com.campus.market.dto.ProductVO;
import com.campus.market.dto.ShopProductReviewVO;
import com.campus.market.dto.ShopVO;
import com.campus.market.service.ShopService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;

/**
 * 店铺维度公开接口（首页店铺列表与店铺页使用，无需登录）
 */
@RestController
@RequestMapping("/api/shops")
public class ShopController {

    @Resource
    private ShopService shopService;

    /** 店铺列表：仅审核通过的商家，按开店时间倒序 */
    @GetMapping
    public Result<IPage<ShopVO>> list(@RequestParam(required = false) String keyword,
                                      @RequestParam(defaultValue = "1") Integer page,
                                      @RequestParam(defaultValue = "8") Integer size) {
        return Result.success(shopService.listShops(keyword, page, size));
    }

    /** 店铺详情（含在售数/库存/销量/评分） */
    @GetMapping("/{id}")
    public Result<ShopVO> detail(@PathVariable("id") Long merchantId) {
        return Result.success(shopService.shopDetail(merchantId));
    }

    /** 店内已发布商品 */
    @GetMapping("/{id}/products")
    public Result<IPage<ProductVO>> products(@PathVariable("id") Long merchantId,
                                             @RequestParam(required = false) String sort,
                                             @RequestParam(defaultValue = "1") Integer page,
                                             @RequestParam(defaultValue = "12") Integer size) {
        return Result.success(shopService.listShopProducts(merchantId, sort, page, size));
    }

    /** 店内商品评价（带商品名） */
    @GetMapping("/{id}/product-reviews")
    public Result<IPage<ShopProductReviewVO>> productReviews(@PathVariable("id") Long merchantId,
                                                             @RequestParam(defaultValue = "1") Integer page,
                                                             @RequestParam(defaultValue = "10") Integer size) {
        return Result.success(shopService.listShopProductReviews(merchantId, page, size));
    }

    /** 店铺评价（买家对商家服务的评价） */
    @GetMapping("/{id}/shop-reviews")
    public Result<IPage<ProductReviewVO>> shopReviews(@PathVariable("id") Long merchantId,
                                                      @RequestParam(defaultValue = "1") Integer page,
                                                      @RequestParam(defaultValue = "10") Integer size) {
        return Result.success(shopService.listShopShopReviews(merchantId, page, size));
    }
}
