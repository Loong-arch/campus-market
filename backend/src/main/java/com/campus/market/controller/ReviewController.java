package com.campus.market.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.common.BusinessException;
import com.campus.market.common.Result;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.BuyerReviewSummaryVO;
import com.campus.market.dto.MyMerchantReviewVO;
import com.campus.market.dto.MyReceivedBuyerReviewVO;
import com.campus.market.dto.MyReviewVO;
import com.campus.market.dto.ProductReviewVO;
import com.campus.market.dto.ReviewDTO;
import com.campus.market.service.ReviewService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;

/**
 * 评价接口
 * 买家评价商品、买家评价商家服务、商家评价买家
 */
@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    @Resource
    private ReviewService reviewService;

    /**
     * 买家评价商品（文字 + 五星）
     * body: { "productId": 1, "orderItemId": 1, "content": "...", "rating": 5 }
     */
    @PostMapping("/product")
    public Result<Void> reviewProduct(@RequestAttribute("userId") Long userId,
                                      @RequestAttribute("role") String role,
                                      @Valid @RequestBody ReviewDTO dto) {
        checkRole(role, "user");
        reviewService.reviewProduct(userId, dto);
        return Result.success("评价成功", null);
    }

    /**
     * 买家评价商家服务（文字 + 五星）
     * body: { "merchantId": 1, "orderId": 1, "content": "...", "rating": 5 }
     */
    @PostMapping("/merchant")
    public Result<Void> reviewMerchant(@RequestAttribute("userId") Long userId,
                                       @RequestAttribute("role") String role,
                                       @Valid @RequestBody ReviewDTO dto) {
        checkRole(role, "user");
        reviewService.reviewMerchant(userId, dto);
        return Result.success("评价成功", null);
    }

    /**
     * 商家评价买家（影响买家好评率）
     * body: { "userId": 1, "orderId": 1, "content": "...", "rating": 5 }
     */
    @PostMapping("/buyer")
    public Result<Void> reviewBuyer(@RequestAttribute("userId") Long merchantId,
                                    @RequestAttribute("role") String role,
                                    @Valid @RequestBody ReviewDTO dto) {
        checkRole(role, "merchant");
        reviewService.reviewBuyer(merchantId, dto);
        return Result.success("评价成功", null);
    }

    /**
     * 商家修改已发表的买家评价（仅评分与内容）
     * PUT /api/reviews/buyer/{id}
     */
    @PutMapping("/buyer/{id}")
    public Result<Void> updateBuyerReview(@RequestAttribute("userId") Long merchantId,
                                          @RequestAttribute("role") String role,
                                          @PathVariable("id") Long id,
                                          @Valid @RequestBody ReviewDTO dto) {
        checkRole(role, "merchant");
        reviewService.updateBuyerReview(merchantId, id, dto);
        return Result.success("修改成功", null);
    }

    /**
     * 用户端：商家对我的评价
     * GET /api/reviews/buyer/mine?page=1&size=10
     */
    @GetMapping("/buyer/mine")
    public Result<IPage<MyReceivedBuyerReviewVO>> myReceivedBuyerReviews(
            @RequestAttribute("userId") Long userId,
            @RequestAttribute("role") String role,
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "10") Integer size) {
        checkRole(role, "user");
        return Result.success(reviewService.listMyReceivedBuyerReviews(userId, page, size));
    }

    /**
     * 用户端：买家信用汇总（商家给我的好评率）
     * GET /api/reviews/buyer/summary
     */
    @GetMapping("/buyer/summary")
    public Result<BuyerReviewSummaryVO> buyerReviewSummary(@RequestAttribute("userId") Long userId,
                                                           @RequestAttribute("role") String role) {
        checkRole(role, "user");
        return Result.success(reviewService.buyerReviewSummary(userId));
    }

    /** 角色校验：仅允许指定角色访问 */
    private void checkRole(String role, String expected) {
        if (!expected.equals(role)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }

    /**
     * 我写过的商品评价（含商品与商家信息）
     * GET /api/reviews/mine?page=1&size=10
     */
    @GetMapping("/mine")
    public Result<IPage<MyReviewVO>> myReviews(@RequestAttribute("userId") Long userId,
                                               @RequestAttribute("role") String role,
                                               @RequestParam(value = "page", defaultValue = "1") Integer page,
                                               @RequestParam(value = "size", defaultValue = "10") Integer size) {
        checkRole(role, "user");
        return Result.success(reviewService.listMyReviews(userId, page, size));
    }

    /**
     * 修改自己写的商品评价（仅评分与内容，不允许改评价对象）
     * PUT /api/reviews/product/{id}
     * body: { "content": "...", "rating": 5 }
     */
    @PutMapping("/product/{id}")
    public Result<Void> updateProductReview(@RequestAttribute("userId") Long userId,
                                            @RequestAttribute("role") String role,
                                            @PathVariable("id") Long id,
                                            @Valid @RequestBody ReviewDTO dto) {
        checkRole(role, "user");
        reviewService.updateProductReview(userId, id, dto);
        return Result.success("修改成功", null);
    }

    /**
     * 我写过的商家评价（含商家信息）
     * GET /api/reviews/merchant/mine?page=1&size=10
     */
    @GetMapping("/merchant/mine")
    public Result<IPage<MyMerchantReviewVO>> myMerchantReviews(@RequestAttribute("userId") Long userId,
                                                               @RequestAttribute("role") String role,
                                                               @RequestParam(value = "page", defaultValue = "1") Integer page,
                                                               @RequestParam(value = "size", defaultValue = "10") Integer size) {
        checkRole(role, "user");
        return Result.success(reviewService.listMyMerchantReviews(userId, page, size));
    }

    /**
     * 修改自己写的商家评价（仅评分与内容，不允许改评价对象）
     * PUT /api/reviews/merchant/{id}
     * body: { "content": "...", "rating": 5 }
     */
    @PutMapping("/merchant/{id}")
    public Result<Void> updateMerchantReview(@RequestAttribute("userId") Long userId,
                                             @RequestAttribute("role") String role,
                                             @PathVariable("id") Long id,
                                             @Valid @RequestBody ReviewDTO dto) {
        checkRole(role, "user");
        reviewService.updateMerchantReview(userId, id, dto);
        return Result.success("修改成功", null);
    }

    /**
     * 某商家收到的买家评价（公开，商品详情展示商家评价使用）
     * GET /api/reviews/merchant/{merchantId}?page=1&size=10
     */
    @GetMapping("/merchant/{merchantId:\\d+}")
    public Result<IPage<ProductReviewVO>> merchantReviews(@PathVariable("merchantId") Long merchantId,
                                                          @RequestParam(value = "page", defaultValue = "1") Integer page,
                                                          @RequestParam(value = "size", defaultValue = "10") Integer size) {
        return Result.success(reviewService.listMerchantReviews(merchantId, page, size));
    }
}
