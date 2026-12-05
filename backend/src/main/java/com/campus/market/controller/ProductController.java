package com.campus.market.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.common.BusinessException;
import com.campus.market.common.Result;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.ProductPublishDTO;
import com.campus.market.dto.ProductReviewVO;
import com.campus.market.dto.ProductVO;
import com.campus.market.service.ProductService;
import com.campus.market.service.ReviewService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

/**
 * 商品接口
 * 列表/详情公开访问；发布/下架需商家登录
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    @Resource
    private ProductService productService;

    @Resource
    private ReviewService reviewService;

    /**
     * 商家发布商品（含多图上传），状态待审核
     * 需商家 token
     */
    @PostMapping
    public Result<Long> publish(@RequestAttribute("userId") Long merchantId,
                                @RequestAttribute("role") String role,
                                @Valid @ModelAttribute ProductPublishDTO dto,
                                @RequestParam(value = "images", required = false) List<MultipartFile> images) {
        checkRole(role, "merchant");
        Long productId = productService.publishProduct(merchantId, dto, images);
        return Result.success("发布成功，等待管理员审核", productId);
    }

    /**
     * 商品列表（公开），支持名称搜索、类别筛选与排序
     * sort 可选：price_asc / price_desc / sales / rate
     * category 可选：精确匹配商品类别，为空/不传表示不限类别
     */
    @GetMapping
    public Result<IPage<ProductVO>> list(@RequestParam(required = false) String keyword,
                                        @RequestParam(required = false) String category,
                                        @RequestParam(required = false) String sort,
                                        @RequestParam(defaultValue = "1") Integer page,
                                        @RequestParam(defaultValue = "10") Integer size) {
        return Result.success(productService.listProducts(keyword, category, sort, page, size));
    }

    /**
     * 已发布商品的类别集合（公开，首页类别筛选下拉用）
     */
    @GetMapping("/categories")
    public Result<List<String>> categories() {
        return Result.success(productService.listCategories());
    }

    /**
     * 商品详情（公开），含图片列表
     */
    @GetMapping("/{id}")
    public Result<ProductVO> detail(@PathVariable("id") Long productId) {
        return Result.success(productService.detailProduct(productId));
    }

    /**
     * 商品评价列表（公开，商品详情页展示）
     * GET /api/products/{id}/reviews?page=1&size=10
     */
    @GetMapping("/{id}/reviews")
    public Result<IPage<ProductReviewVO>> reviews(@PathVariable("id") Long productId,
                                                  @RequestParam(value = "page", defaultValue = "1") Integer page,
                                                  @RequestParam(value = "size", defaultValue = "10") Integer size) {
        return Result.success(reviewService.listProductReviews(productId, page, size));
    }

    /**
     * 商家下架商品
     * 需商家 token
     */
    @PutMapping("/{id}/off-shelf")
    public Result<Void> offShelf(@RequestAttribute("userId") Long merchantId,
                                 @RequestAttribute("role") String role,
                                 @PathVariable("id") Long productId) {
        checkRole(role, "merchant");
        productService.offShelf(merchantId, productId);
        return Result.success();
    }

    /**
     * 角色校验：仅允许商家访问
     */
    private void checkRole(String role, String expected) {
        if (!expected.equals(role)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
