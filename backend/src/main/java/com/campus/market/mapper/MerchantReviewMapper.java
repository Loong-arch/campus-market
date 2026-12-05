package com.campus.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.market.dto.ShopStatRow;
import com.campus.market.entity.MerchantReview;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 买家对商家服务评价 Mapper
 */
public interface MerchantReviewMapper extends BaseMapper<MerchantReview> {

    /**
     * 商家在窗口内的服务评价条数与星级合计
     */
    @Select("SELECT COUNT(*) AS cnt, COALESCE(SUM(rating), 0) AS total " +
            "FROM merchant_review WHERE merchant_id = #{merchantId} AND create_time >= #{since}")
    Map<String, Object> statByMerchant(@Param("merchantId") Long merchantId,
                                       @Param("since") LocalDateTime since);

    /**
     * 批量统计各商家的店铺评价条数、平均星级、好评条数（店铺列表/工作台）
     */
    @Select("<script>SELECT merchant_id AS merchantId, COUNT(*) AS reviewCount, " +
            "AVG(rating) AS avgRating, COUNT(CASE WHEN rating >= 4 THEN 1 END) AS goodCount " +
            "FROM merchant_review WHERE merchant_id IN " +
            "<foreach collection='merchantIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "GROUP BY merchant_id</script>")
    List<ShopStatRow> statByMerchants(@Param("merchantIds") List<Long> merchantIds);
}
