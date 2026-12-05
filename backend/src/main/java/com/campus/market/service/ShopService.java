package com.campus.market.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.dto.MerchantDashboardVO;
import com.campus.market.dto.ProductReviewVO;
import com.campus.market.dto.ProductVO;
import com.campus.market.dto.ShopProductReviewVO;
import com.campus.market.dto.ShopVO;

/**
 * 店铺维度服务
 * 用户端：首页店铺列表、店铺详情、店内商品与评价；
 * 商家端：自己店铺的工作台汇总。
 * 所有数据来自现有表实时聚合，不新增表与字段。
 */
public interface ShopService {

    /**
     * 店铺列表（仅审核通过的商家），按开店时间倒序
     * @param keyword 店铺名/商家名称关键词
     */
    IPage<ShopVO> listShops(String keyword, Integer page, Integer size);

    /**
     * 店铺详情（仅审核通过的商家）
     */
    ShopVO shopDetail(Long merchantId);

    /**
     * 店内已发布商品（含封面、库存、销量）
     * @param sort 排序：price_asc / price_desc / sales / 默认最新
     */
    IPage<ProductVO> listShopProducts(Long merchantId, String sort, Integer page, Integer size);

    /**
     * 店内商品评价（带商品名与评价人信息），倒序分页
     */
    IPage<ShopProductReviewVO> listShopProductReviews(Long merchantId, Integer page, Integer size);

    /**
     * 店内店铺评价（买家对商家服务的评价），倒序分页
     */
    IPage<ProductReviewVO> listShopShopReviews(Long merchantId, Integer page, Integer size);

    /**
     * 商家店铺工作台：店铺指标、商品经营明细、最近两类评价
     */
    MerchantDashboardVO merchantDashboard(Long merchantId);
}
