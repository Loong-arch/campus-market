package com.campus.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.market.dto.ShopStatRow;
import com.campus.market.entity.ProductReview;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 商品评价 Mapper
 */
public interface ProductReviewMapper extends BaseMapper<ProductReview> {

    /**
     * 商家在窗口内的商品评价条数与星级合计（满意度按条数加权）
     */
    @Select("SELECT COUNT(*) AS cnt, COALESCE(SUM(pr.rating), 0) AS total " +
            "FROM product_review pr JOIN order_item oi ON oi.id = pr.order_item_id " +
            "WHERE oi.merchant_id = #{merchantId} AND pr.create_time >= #{since}")
    Map<String, Object> statByMerchant(@Param("merchantId") Long merchantId,
                                       @Param("since") LocalDateTime since);

    /**
     * 批量统计各商品的评价条数、平均星级、好评条数（商品列表/店铺工作台）
     */
    @Select("<script>SELECT product_id AS productId, COUNT(*) AS reviewCount, " +
            "AVG(rating) AS avgRating, COUNT(CASE WHEN rating >= 4 THEN 1 END) AS goodCount " +
            "FROM product_review WHERE product_id IN " +
            "<foreach collection='productIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "GROUP BY product_id</script>")
    List<ShopStatRow> statByProducts(@Param("productIds") List<Long> productIds);

    /**
     * 批量统计各商家的商品评价条数、平均星级、好评条数（店铺列表）
     */
    @Select("<script>SELECT p.merchant_id AS merchantId, COUNT(*) AS reviewCount, " +
            "AVG(pr.rating) AS avgRating, COUNT(CASE WHEN pr.rating >= 4 THEN 1 END) AS goodCount " +
            "FROM product_review pr JOIN product p ON p.id = pr.product_id " +
            "WHERE p.merchant_id IN " +
            "<foreach collection='merchantIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "GROUP BY p.merchant_id</script>")
    List<ShopStatRow> statByMerchants(@Param("merchantIds") List<Long> merchantIds);
}
