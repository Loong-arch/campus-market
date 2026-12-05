package com.campus.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.market.dto.ShopStatRow;
import com.campus.market.entity.Product;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 商品 Mapper
 */
public interface ProductMapper extends BaseMapper<Product> {

    /**
     * 扣减库存并增加销量（下单）
     * 条件 stock >= quantity 保证库存充足才扣，防止超卖
     * @return 受影响行数，0 表示库存不足
     */
    @Update("UPDATE product SET stock = stock - #{quantity}, sales_count = sales_count + #{quantity} " +
            "WHERE id = #{productId} AND stock >= #{quantity}")
    int deductStock(@Param("productId") Long productId, @Param("quantity") Integer quantity);

    /**
     * 批量统计各商家的在售商品数、总库存、累计销量（店铺列表/店铺页使用）
     * 只统计已发布（status=2）且未删除的商品，一次查询避免 N+1
     */
    @Select("<script>SELECT merchant_id AS merchantId, COUNT(*) AS productCount, " +
            "COALESCE(SUM(stock), 0) AS totalStock, COALESCE(SUM(sales_count), 0) AS totalSales " +
            "FROM product WHERE status = 2 AND deleted = 0 AND merchant_id IN " +
            "<foreach collection='merchantIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "GROUP BY merchant_id</script>")
    List<ShopStatRow> statOnSaleByMerchants(@Param("merchantIds") List<Long> merchantIds);
}
