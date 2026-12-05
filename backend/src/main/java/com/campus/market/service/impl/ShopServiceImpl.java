package com.campus.market.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.market.common.BusinessException;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.MerchantDashboardVO;
import com.campus.market.dto.ProductReviewVO;
import com.campus.market.dto.ProductVO;
import com.campus.market.dto.ShopProductReviewVO;
import com.campus.market.dto.ShopStatRow;
import com.campus.market.dto.ShopVO;
import com.campus.market.entity.Merchant;
import com.campus.market.entity.MerchantLevel;
import com.campus.market.entity.Product;
import com.campus.market.entity.ProductImage;
import com.campus.market.entity.ProductReview;
import com.campus.market.entity.User;
import com.campus.market.mapper.MerchantLevelMapper;
import com.campus.market.mapper.MerchantMapper;
import com.campus.market.mapper.MerchantReviewMapper;
import com.campus.market.mapper.ProductImageMapper;
import com.campus.market.mapper.ProductMapper;
import com.campus.market.mapper.ProductReviewMapper;
import com.campus.market.mapper.UserMapper;
import com.campus.market.service.ReviewService;
import com.campus.market.service.ShopService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 店铺维度服务实现
 * 说明：店铺指标全部由 merchant/product/product_review/merchant_review 实时聚合，
 * 不新增表或字段；无评价时评分返回 null，由前端展示“暂无评价”。
 */
@Service
public class ShopServiceImpl implements ShopService {

    /** 商家审核通过 */
    private static final int MERCHANT_APPROVED = 1;
    /** 商品已发布 */
    private static final int PRODUCT_PUBLISHED = 2;

    @Resource
    private MerchantMapper merchantMapper;

    @Resource
    private ProductMapper productMapper;

    @Resource
    private ProductImageMapper productImageMapper;

    @Resource
    private ProductReviewMapper productReviewMapper;

    @Resource
    private MerchantReviewMapper merchantReviewMapper;

    @Resource
    private MerchantLevelMapper merchantLevelMapper;

    @Resource
    private UserMapper userMapper;

    @Resource
    private ReviewService reviewService;

    /**⾸⻚店铺⻚签（仅审核通过的商家）**/
    @Override
    public IPage<ShopVO> listShops(String keyword, Integer page, Integer size) {
        Page<Merchant> pageObj = new Page<>(page == null ? 1 : page, size == null ? 8 : size);
        LambdaQueryWrapper<Merchant> wrapper = new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getStatus, MERCHANT_APPROVED)
                // 关店商家不在前台店铺列表展示
                .eq(Merchant::getShopClosed, 0)
                .eq(Merchant::getDeleted, 0);
        if (StrUtil.isNotBlank(keyword)) {
            wrapper.and(q -> q.like(Merchant::getShopName, keyword)
                    .or().like(Merchant::getName, keyword));
        }
        wrapper.orderByDesc(Merchant::getCreateTime).orderByDesc(Merchant::getId);
        IPage<Merchant> merchantPage = merchantMapper.selectPage(pageObj, wrapper);

        List<Merchant> records = merchantPage.getRecords();
        List<Long> merchantIds = records.stream().map(Merchant::getId).collect(Collectors.toList());
        Map<Long, ShopStatRow> productStats = queryProductStats(merchantIds);
        Map<Long, ShopStatRow> serviceStats = queryServiceStats(merchantIds);
        Map<Long, ShopStatRow> productReviewStats = queryShopProductReviewStats(merchantIds);

        Page<ShopVO> voPage = new Page<>(merchantPage.getCurrent(), merchantPage.getSize(), merchantPage.getTotal());
        voPage.setRecords(records.stream()
                .map(m -> buildShop(m, productStats.get(m.getId()),
                        serviceStats.get(m.getId()), productReviewStats.get(m.getId())))
                .collect(Collectors.toList()));
        return voPage;
    }

    /**店铺详情**/
    @Override
    public ShopVO shopDetail(Long merchantId) {
        Merchant merchant = requireApprovedMerchant(merchantId);
        List<Long> ids = Collections.singletonList(merchantId);
        return buildShop(merchant,
                queryProductStats(ids).get(merchantId),
                queryServiceStats(ids).get(merchantId),
                queryShopProductReviewStats(ids).get(merchantId));
    }

    /**店内商品⽹格**/
    @Override
    public IPage<ProductVO> listShopProducts(Long merchantId, String sort, Integer page, Integer size) {
        Merchant merchant = requireApprovedMerchant(merchantId);
        Page<Product> pageObj = new Page<>(page == null ? 1 : page, size == null ? 12 : size);
        // 关店期间店内商品全部不可见，返回空分页
        if (Integer.valueOf(1).equals(merchant.getShopClosed())) {
            return new Page<>(pageObj.getCurrent(), pageObj.getSize(), 0);
        }
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<Product>()
                .eq(Product::getMerchantId, merchantId)
                .eq(Product::getStatus, PRODUCT_PUBLISHED)
                .eq(Product::getDeleted, 0);
        if ("price_asc".equals(sort)) {
            wrapper.orderByAsc(Product::getDiscountPrice);
        } else if ("price_desc".equals(sort)) {
            wrapper.orderByDesc(Product::getDiscountPrice);
        } else if ("sales".equals(sort)) {
            wrapper.orderByDesc(Product::getSalesCount);
        } else {
            wrapper.orderByDesc(Product::getCreateTime).orderByDesc(Product::getId);
        }
        IPage<Product> productPage = productMapper.selectPage(pageObj, wrapper);
        List<Product> records = productPage.getRecords();
        Map<Long, String> coverMap = queryCovers(records.stream().map(Product::getId).collect(Collectors.toList()));

        Page<ProductVO> voPage = new Page<>(productPage.getCurrent(), productPage.getSize(), productPage.getTotal());
        voPage.setRecords(records.stream().map(p -> {
            ProductVO vo = new ProductVO();
            BeanUtils.copyProperties(p, vo);
            vo.setCoverImage(coverMap.get(p.getId()));
            vo.setShopName(merchant.getShopName());
            vo.setMerchantName(merchant.getName());
            return vo;
        }).collect(Collectors.toList()));
        return voPage;
    }

    /**店内商品评价（带商品名）**/
    @Override
    public IPage<ShopProductReviewVO> listShopProductReviews(Long merchantId, Integer page, Integer size) {
        Page<ProductReview> pageObj = new Page<>(page == null ? 1 : page, size == null ? 10 : size);
        List<Long> productIds = productMapper.selectList(new LambdaQueryWrapper<Product>()
                        .select(Product::getId)
                        .eq(Product::getMerchantId, merchantId)
                        .eq(Product::getDeleted, 0))
                .stream().map(Product::getId).collect(Collectors.toList());
        if (productIds.isEmpty()) {
            return new Page<>(pageObj.getCurrent(), pageObj.getSize(), 0);
        }
        IPage<ProductReview> reviewPage = productReviewMapper.selectPage(pageObj,
                new LambdaQueryWrapper<ProductReview>()
                        .in(ProductReview::getProductId, productIds)
                        .orderByDesc(ProductReview::getId));
        List<ProductReview> records = reviewPage.getRecords();
        Map<Long, User> userMap = queryUsers(records.stream()
                .map(ProductReview::getUserId).collect(Collectors.toSet()));
        Map<Long, String> productNameMap = productIds.isEmpty() ? new HashMap<>()
                : productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Product::getName, (a, b) -> a));

        Page<ShopProductReviewVO> voPage = new Page<>(reviewPage.getCurrent(), reviewPage.getSize(), reviewPage.getTotal());
        voPage.setRecords(records.stream().map(r -> {
            ShopProductReviewVO vo = new ShopProductReviewVO();
            BeanUtils.copyProperties(r, vo);
            vo.setProductName(productNameMap.get(r.getProductId()));
            User user = userMap.get(r.getUserId());
            if (user != null) {
                vo.setUserNickname(StrUtil.isNotBlank(user.getName()) ? user.getName() : user.getUsername());
                vo.setUserAvatar(user.getAvatar());
            } else {
                // 买家已注销：统一显示兜底昵称
                vo.setUserNickname("已注销用户");
            }
            vo.setContent(r.getContent() == null ? "" : r.getContent());
            return vo;
        }).collect(Collectors.toList()));
        return voPage;
    }

    /**店内店铺服务评价**/
    @Override
    public IPage<ProductReviewVO> listShopShopReviews(Long merchantId, Integer page, Integer size) {
        return reviewService.listMerchantReviews(merchantId, page, size);
    }

    /**商家⼯作台：指标 + 商品经营明细 + 最近评价**/
    @Override
    public MerchantDashboardVO merchantDashboard(Long merchantId) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null || Integer.valueOf(1).equals(merchant.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }

        List<Product> products = productMapper.selectList(new LambdaQueryWrapper<Product>()
                .eq(Product::getMerchantId, merchantId)
                .eq(Product::getDeleted, 0)
                .orderByDesc(Product::getId));
        List<Long> productIds = products.stream().map(Product::getId).collect(Collectors.toList());
        Map<Long, String> coverMap = queryCovers(productIds);
        Map<Long, ShopStatRow> rowMap = productIds.isEmpty() ? new HashMap<>()
                : productReviewMapper.statByProducts(productIds).stream()
                .collect(Collectors.toMap(ShopStatRow::getProductId, Function.identity(), (a, b) -> a));

        MerchantDashboardVO vo = new MerchantDashboardVO();
        vo.setShop(buildShop(merchant,
                queryProductStats(Collections.singletonList(merchantId)).get(merchantId),
                queryServiceStats(Collections.singletonList(merchantId)).get(merchantId),
                queryShopProductReviewStats(Collections.singletonList(merchantId)).get(merchantId)));
        MerchantLevel level = merchant.getLevel() == null ? null : merchantLevelMapper.selectById(merchant.getLevel());
        vo.setFeeRate(level == null ? null : level.getFeeRate());

        vo.setPendingCount((int) products.stream().filter(p -> Integer.valueOf(1).equals(p.getStatus())).count());
        vo.setOffShelfCount((int) products.stream().filter(p -> Integer.valueOf(5).equals(p.getStatus())).count());

        // 商品评价总数与加权平均，用于工作台概览
        int reviewTotal = 0;
        BigDecimal starSum = BigDecimal.ZERO;
        for (ShopStatRow row : rowMap.values()) {
            if (row.getReviewCount() != null && row.getAvgRating() != null) {
                reviewTotal += row.getReviewCount();
                starSum = starSum.add(row.getAvgRating().multiply(BigDecimal.valueOf(row.getReviewCount())));
            }
        }
        vo.setProductAvgRating(reviewTotal == 0 ? null
                : starSum.divide(BigDecimal.valueOf(reviewTotal), 2, RoundingMode.HALF_UP));
        ShopStatRow serviceStat = queryServiceStats(Collections.singletonList(merchantId)).get(merchantId);
        vo.setShopAvgRating(serviceStat == null || serviceStat.getAvgRating() == null ? null
                : serviceStat.getAvgRating().setScale(2, RoundingMode.HALF_UP));

        List<MerchantDashboardVO.ProductStat> stats = new ArrayList<>();
        for (Product p : products) {
            MerchantDashboardVO.ProductStat stat = new MerchantDashboardVO.ProductStat();
            BeanUtils.copyProperties(p, stat);
            stat.setPrice(p.getDiscountPrice());
            stat.setCoverImage(coverMap.get(p.getId()));
            ShopStatRow row = rowMap.get(p.getId());
            int count = row == null || row.getReviewCount() == null ? 0 : row.getReviewCount();
            stat.setReviewCount(count);
            if (count > 0 && row.getAvgRating() != null) {
                stat.setAvgRating(row.getAvgRating().setScale(2, RoundingMode.HALF_UP));
                int good = row.getGoodCount() == null ? 0 : row.getGoodCount();
                stat.setGoodRate(BigDecimal.valueOf(good * 100L)
                        .divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP));
            }
            stats.add(stat);
        }
        vo.setProducts(stats);
        vo.setProductReviews(listShopProductReviews(merchantId, 1, 10).getRecords());
        vo.setShopReviews(listShopShopReviews(merchantId, 1, 10).getRecords());
        return vo;
    }

    /** 校验商家存在且审核通过，否则视为不存在（前台不暴露未审核店铺） */
    private Merchant requireApprovedMerchant(Long merchantId) {
        Merchant merchant = merchantId == null ? null : merchantMapper.selectById(merchantId);
        if (merchant == null || !Integer.valueOf(MERCHANT_APPROVED).equals(merchant.getStatus())
                || Integer.valueOf(1).equals(merchant.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND);
        }
        return merchant;
    }

    /** 组装店铺 VO，缺省指标补 0、无评价评分留空 */
    private ShopVO buildShop(Merchant merchant, ShopStatRow productStat,
                             ShopStatRow serviceStat, ShopStatRow reviewStat) {
        ShopVO vo = new ShopVO();
        vo.setId(merchant.getId());
        vo.setShopName(merchant.getShopName());
        vo.setMerchantName(merchant.getName());
        vo.setLevel(merchant.getLevel() == null ? 1 : merchant.getLevel());
        vo.setCreateTime(merchant.getCreateTime());
        vo.setProductCount(productStat == null || productStat.getProductCount() == null ? 0 : productStat.getProductCount());
        vo.setTotalStock(productStat == null || productStat.getTotalStock() == null ? 0 : productStat.getTotalStock());
        vo.setTotalSales(productStat == null || productStat.getTotalSales() == null ? 0 : productStat.getTotalSales());
        vo.setProductReviewCount(reviewStat == null || reviewStat.getReviewCount() == null ? 0 : reviewStat.getReviewCount());
        if (serviceStat != null && serviceStat.getReviewCount() != null && serviceStat.getReviewCount() > 0) {
            vo.setReviewCount(serviceStat.getReviewCount());
            if (serviceStat.getAvgRating() != null) {
                vo.setRating(serviceStat.getAvgRating().setScale(2, RoundingMode.HALF_UP));
            }
            int good = serviceStat.getGoodCount() == null ? 0 : serviceStat.getGoodCount();
            vo.setGoodRate(BigDecimal.valueOf(good * 100L)
                    .divide(BigDecimal.valueOf(serviceStat.getReviewCount()), 2, RoundingMode.HALF_UP));
        } else {
            vo.setReviewCount(0);
        }
        vo.setClosed(merchant.getShopClosed() == null ? 0 : merchant.getShopClosed());
        return vo;
    }

    private Map<Long, ShopStatRow> queryProductStats(List<Long> merchantIds) {
        if (merchantIds.isEmpty()) {
            return new HashMap<>();
        }
        return productMapper.statOnSaleByMerchants(merchantIds).stream()
                .collect(Collectors.toMap(ShopStatRow::getMerchantId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, ShopStatRow> queryServiceStats(List<Long> merchantIds) {
        if (merchantIds.isEmpty()) {
            return new HashMap<>();
        }
        return merchantReviewMapper.statByMerchants(merchantIds).stream()
                .collect(Collectors.toMap(ShopStatRow::getMerchantId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, ShopStatRow> queryShopProductReviewStats(List<Long> merchantIds) {
        if (merchantIds.isEmpty()) {
            return new HashMap<>();
        }
        return productReviewMapper.statByMerchants(merchantIds).stream()
                .collect(Collectors.toMap(ShopStatRow::getMerchantId, Function.identity(), (a, b) -> a));
    }

    /** 批量取商品首图作为封面 */
    private Map<Long, String> queryCovers(List<Long> productIds) {
        Map<Long, String> coverMap = new HashMap<>();
        if (productIds.isEmpty()) {
            return coverMap;
        }
        List<ProductImage> images = productImageMapper.selectList(new LambdaQueryWrapper<ProductImage>()
                .in(ProductImage::getProductId, productIds)
                .orderByAsc(ProductImage::getSortOrder)
                .orderByAsc(ProductImage::getId));
        for (ProductImage image : images) {
            coverMap.putIfAbsent(image.getProductId(), image.getImageUrl());
        }
        return coverMap;
    }

    private Map<Long, User> queryUsers(Set<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return new HashMap<>();
        }
        return userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
    }
}
