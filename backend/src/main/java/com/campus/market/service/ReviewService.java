package com.campus.market.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.dto.BuyerReviewGroupVO;
import com.campus.market.dto.BuyerReviewPendingVO;
import com.campus.market.dto.BuyerReviewStatsVO;
import com.campus.market.dto.BuyerReviewSummaryVO;
import com.campus.market.dto.MyMerchantReviewVO;
import com.campus.market.dto.MyReceivedBuyerReviewVO;
import com.campus.market.dto.MyReviewVO;
import com.campus.market.dto.ProductReviewVO;
import com.campus.market.dto.ReviewDTO;

/**
 * 评价服务接口
 * 覆盖：买家评价商品、买家评价商家服务、商家评价买家，以及评价查询
 */
public interface ReviewService {

    /**
     * 买家评价商品（文字 + 五星），更新商品好评率
     * @param userId 买家用户ID
     * @param dto    评价表单（productId/orderItemId/content/rating）
     */
    void reviewProduct(Long userId, ReviewDTO dto);

    /**
     * 买家评价商家服务（文字 + 五星）
     * @param userId 买家用户ID
     * @param dto    评价表单（merchantId/orderId/content/rating）
     */
    void reviewMerchant(Long userId, ReviewDTO dto);

    /**
     * 商家评价买家，更新买家商家好评率
     * @param merchantId 商家ID
     * @param dto        评价表单（userId/orderItemId/orderId/type/content/rating）
     */
    void reviewBuyer(Long merchantId, ReviewDTO dto);

    /**
     * 商家修改已发表的买家评价（仅评分与内容）
     */
    void updateBuyerReview(Long merchantId, Long reviewId, ReviewDTO dto);

    /**
     * 商家待评价买家列表（购买 + 退货），分页
     */
    IPage<BuyerReviewPendingVO> listPendingBuyerReviews(Long merchantId, Integer type, Integer page, Integer size);

    /**
     * 商家已评价分组列表（groupBy=order|buyer），分页
     */
    IPage<BuyerReviewGroupVO> listMerchantBuyerReviewGroups(Long merchantId, String groupBy, Integer type,
                                                            String keyword, Integer page, Integer size);

    /**
     * 商家端买家评价统计
     */
    BuyerReviewStatsVO buyerReviewStats(Long merchantId);

    /**
     * 用户端：商家对我的评价，分页倒序
     */
    IPage<MyReceivedBuyerReviewVO> listMyReceivedBuyerReviews(Long userId, Integer page, Integer size);

    /**
     * 用户端：买家信用汇总
     */
    BuyerReviewSummaryVO buyerReviewSummary(Long userId);

    /**
     * 按商品查询评价（公开，商品详情使用），分页倒序
     * @param productId 商品ID
     * @param page      页码
     * @param size      每页条数
     */
    IPage<ProductReviewVO> listProductReviews(Long productId, Integer page, Integer size);

    /**
     * 查询当前用户写过的商品评价，分页倒序，附带商品与商家信息
     * @param userId 当前用户ID
     * @param page   页码
     * @param size   每页条数
     */
    IPage<MyReviewVO> listMyReviews(Long userId, Integer page, Integer size);

    /**
     * 修改自己写的商品评价（仅允许改评分与内容，不允许改评价对象）
     * @param userId   当前用户ID，用于校验评价归属
     * @param reviewId 评价ID
     * @param dto      评价表单（content/rating）
     */
    void updateProductReview(Long userId, Long reviewId, ReviewDTO dto);

    /**
     * 查询当前用户写过的商家评价，分页倒序，附带商家信息
     * @param userId 当前用户ID
     * @param page   页码
     * @param size   每页条数
     */
    IPage<MyMerchantReviewVO> listMyMerchantReviews(Long userId, Integer page, Integer size);

    /**
     * 修改自己写的商家评价（仅允许改评分与内容，不允许改评价对象）
     * @param userId   当前用户ID，用于校验评价归属
     * @param reviewId 评价ID
     * @param dto      评价表单（content/rating）
     */
    void updateMerchantReview(Long userId, Long reviewId, ReviewDTO dto);

    /**
     * 按商家查询收到的评价（公开，商品详情展示商家评价使用），分页倒序
     * @param merchantId 商家ID
     * @param page       页码
     * @param size       每页条数
     */
    IPage<ProductReviewVO> listMerchantReviews(Long merchantId, Integer page, Integer size);
}
