package com.campus.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.dto.BuyerReviewItemVO;
import com.campus.market.dto.BuyerReviewPendingVO;
import com.campus.market.dto.MyReceivedBuyerReviewVO;
import com.campus.market.entity.BuyerReview;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 商家对买家评价 Mapper
 * 购买评价（type=1）与退货评价（type=2）共用 buyer_review，按 order_item_id 定位
 */
public interface BuyerReviewMapper extends BaseMapper<BuyerReview> {

    /** 某买家收到的评价条数、星级和、好评（4-5星）条数 */
    @Select("SELECT COUNT(*) AS cnt, COALESCE(SUM(rating), 0) AS total, " +
            "COALESCE(SUM(CASE WHEN rating >= 4 THEN 1 ELSE 0 END), 0) AS goodCount " +
            "FROM buyer_review WHERE user_id = #{userId}")
    Map<String, Object> statByUser(@Param("userId") Long userId);

    /** 商家待评价的已完成购买明细数 */
    @Select("SELECT COUNT(*) FROM order_item oi WHERE oi.merchant_id = #{merchantId} AND oi.status = 3 " +
            "AND NOT EXISTS (SELECT 1 FROM buyer_review br WHERE br.order_item_id = oi.id AND br.type = 1)")
    int countPendingPurchase(@Param("merchantId") Long merchantId);

    /** 商家待评价的已退款明细数（退货已通过） */
    @Select("SELECT COUNT(*) FROM return_request rr JOIN order_item oi ON oi.id = rr.order_item_id " +
            "WHERE oi.merchant_id = #{merchantId} AND rr.status = 1 AND oi.status = 5 " +
            "AND NOT EXISTS (SELECT 1 FROM buyer_review br WHERE br.order_item_id = oi.id AND br.type = 2)")
    int countPendingReturn(@Param("merchantId") Long merchantId);

    /** 商家已评价条数 */
    @Select("SELECT COUNT(*) FROM buyer_review WHERE merchant_id = #{merchantId}")
    int countReviewed(@Param("merchantId") Long merchantId);

    /** 商家已评价平均星级 */
    @Select("SELECT AVG(rating) FROM buyer_review WHERE merchant_id = #{merchantId}")
    BigDecimal avgReviewedRating(@Param("merchantId") Long merchantId);

    /**
     * 待评价列表：已完成购买明细 + 已退款退货明细，联合分页
     */
    @Select("<script>" +
            "SELECT * FROM (" +
            "SELECT oi.id AS orderItemId, oi.order_id AS orderId, o.order_no AS orderNo, o.create_time AS orderTime, " +
            "o.user_id AS userId, COALESCE(u.name, '已注销用户') AS userNickname, u.avatar AS userAvatar, u.buyer_good_rate AS buyerGoodRate, " +
            "oi.product_id AS productId, p.name AS productName, " +
            "(SELECT pi.image_url FROM product_image pi WHERE pi.product_id = oi.product_id ORDER BY pi.sort_order, pi.id LIMIT 1) AS productImage, " +
            "oi.price AS price, oi.quantity AS quantity, oi.subtotal AS subtotal, oi.status AS itemStatus, " +
            "1 AS type, NULL AS returnId " +
            "FROM order_item oi JOIN orders o ON o.id = oi.order_id LEFT JOIN user u ON u.id = o.user_id AND u.deleted = 0 " +
            "LEFT JOIN product p ON p.id = oi.product_id " +
            "WHERE oi.merchant_id = #{merchantId} AND oi.status = 3 " +
            "AND NOT EXISTS (SELECT 1 FROM buyer_review br WHERE br.order_item_id = oi.id AND br.type = 1) " +
            "<if test='type != null and type == 2'> AND 1 = 0 </if>" +
            " UNION ALL " +
            "SELECT oi.id AS orderItemId, oi.order_id AS orderId, o.order_no AS orderNo, o.create_time AS orderTime, " +
            "o.user_id AS userId, COALESCE(u.name, '已注销用户') AS userNickname, u.avatar AS userAvatar, u.buyer_good_rate AS buyerGoodRate, " +
            "oi.product_id AS productId, p.name AS productName, " +
            "(SELECT pi.image_url FROM product_image pi WHERE pi.product_id = oi.product_id ORDER BY pi.sort_order, pi.id LIMIT 1) AS productImage, " +
            "oi.price AS price, oi.quantity AS quantity, oi.subtotal AS subtotal, oi.status AS itemStatus, " +
            "2 AS type, rr.id AS returnId " +
            "FROM return_request rr JOIN order_item oi ON oi.id = rr.order_item_id " +
            "JOIN orders o ON o.id = oi.order_id LEFT JOIN user u ON u.id = o.user_id AND u.deleted = 0 " +
            "LEFT JOIN product p ON p.id = oi.product_id " +
            "WHERE oi.merchant_id = #{merchantId} AND rr.status = 1 AND oi.status = 5 " +
            "AND NOT EXISTS (SELECT 1 FROM buyer_review br WHERE br.order_item_id = oi.id AND br.type = 2) " +
            "<if test='type != null and type == 1'> AND 1 = 0 </if>" +
            ") t ORDER BY t.orderItemId DESC LIMIT #{offset}, #{size}" +
            "</script>")
    List<BuyerReviewPendingVO> listPending(@Param("merchantId") Long merchantId,
                                           @Param("type") Integer type,
                                           @Param("offset") int offset,
                                           @Param("size") int size);

    /** 已评价：按订单分组的当前页订单ID，按最新评价排序 */
    @Select("<script>SELECT br.order_id FROM buyer_review br " +
            "JOIN orders o ON o.id = br.order_id " +
            "LEFT JOIN user u ON u.id = br.user_id AND u.deleted = 0 " +
            "LEFT JOIN order_item oi ON oi.id = br.order_item_id " +
            "LEFT JOIN product p ON p.id = oi.product_id " +
            "WHERE br.merchant_id = #{merchantId} " +
            "<if test='type != null'> AND br.type = #{type}</if>" +
            "<if test=\"keyword != null and keyword != ''\"> AND (o.order_no LIKE CONCAT('%', #{keyword}, '%') " +
            "OR COALESCE(u.name, '已注销用户') LIKE CONCAT('%', #{keyword}, '%') OR p.name LIKE CONCAT('%', #{keyword}, '%'))</if> " +
            "GROUP BY br.order_id ORDER BY MAX(br.id) DESC LIMIT #{offset}, #{size}</script>")
    List<Long> pageReviewedOrderIds(@Param("merchantId") Long merchantId,
                                    @Param("type") Integer type,
                                    @Param("keyword") String keyword,
                                    @Param("offset") int offset,
                                    @Param("size") int size);

    /** 已评价：按订单分组的总数 */
    @Select("<script>SELECT COUNT(DISTINCT br.order_id) FROM buyer_review br " +
            "JOIN orders o ON o.id = br.order_id " +
            "LEFT JOIN user u ON u.id = br.user_id AND u.deleted = 0 " +
            "LEFT JOIN order_item oi ON oi.id = br.order_item_id " +
            "LEFT JOIN product p ON p.id = oi.product_id " +
            "WHERE br.merchant_id = #{merchantId} " +
            "<if test='type != null'> AND br.type = #{type}</if>" +
            "<if test=\"keyword != null and keyword != ''\"> AND (o.order_no LIKE CONCAT('%', #{keyword}, '%') " +
            "OR COALESCE(u.name, '已注销用户') LIKE CONCAT('%', #{keyword}, '%') OR p.name LIKE CONCAT('%', #{keyword}, '%'))</if>" +
            "</script>")
    long countReviewedOrders(@Param("merchantId") Long merchantId,
                             @Param("type") Integer type,
                             @Param("keyword") String keyword);

    /** 已评价：按买家分组的当前页买家ID，按最新评价排序 */
    @Select("<script>SELECT br.user_id FROM buyer_review br " +
            "JOIN orders o ON o.id = br.order_id " +
            "LEFT JOIN user u ON u.id = br.user_id AND u.deleted = 0 " +
            "LEFT JOIN order_item oi ON oi.id = br.order_item_id " +
            "LEFT JOIN product p ON p.id = oi.product_id " +
            "WHERE br.merchant_id = #{merchantId} " +
            "<if test='type != null'> AND br.type = #{type}</if>" +
            "<if test=\"keyword != null and keyword != ''\"> AND (o.order_no LIKE CONCAT('%', #{keyword}, '%') " +
            "OR COALESCE(u.name, '已注销用户') LIKE CONCAT('%', #{keyword}, '%') OR p.name LIKE CONCAT('%', #{keyword}, '%'))</if> " +
            "GROUP BY br.user_id ORDER BY MAX(br.id) DESC LIMIT #{offset}, #{size}</script>")
    List<Long> pageReviewedUserIds(@Param("merchantId") Long merchantId,
                                   @Param("type") Integer type,
                                   @Param("keyword") String keyword,
                                   @Param("offset") int offset,
                                   @Param("size") int size);

    /** 已评价：按买家分组的总数 */
    @Select("<script>SELECT COUNT(DISTINCT br.user_id) FROM buyer_review br " +
            "JOIN orders o ON o.id = br.order_id " +
            "LEFT JOIN user u ON u.id = br.user_id AND u.deleted = 0 " +
            "LEFT JOIN order_item oi ON oi.id = br.order_item_id " +
            "LEFT JOIN product p ON p.id = oi.product_id " +
            "WHERE br.merchant_id = #{merchantId} " +
            "<if test='type != null'> AND br.type = #{type}</if>" +
            "<if test=\"keyword != null and keyword != ''\"> AND (o.order_no LIKE CONCAT('%', #{keyword}, '%') " +
            "OR COALESCE(u.name, '已注销用户') LIKE CONCAT('%', #{keyword}, '%') OR p.name LIKE CONCAT('%', #{keyword}, '%'))</if>" +
            "</script>")
    long countReviewedUsers(@Param("merchantId") Long merchantId,
                            @Param("type") Integer type,
                            @Param("keyword") String keyword);

    /** 已评价：取指定订单集合下的评价明细 */
    @Select("<script>" + BuyerReviewMapper.ITEM_SELECT +
            " WHERE br.merchant_id = #{merchantId} AND br.order_id IN " +
            "<foreach collection='orderIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "<if test='type != null'> AND br.type = #{type}</if> ORDER BY br.id DESC</script>")
    List<BuyerReviewItemVO> listItemsByOrders(@Param("merchantId") Long merchantId,
                                              @Param("orderIds") List<Long> orderIds,
                                              @Param("type") Integer type);

    /** 已评价：取指定买家集合下的评价明细 */
    @Select("<script>" + BuyerReviewMapper.ITEM_SELECT +
            " WHERE br.merchant_id = #{merchantId} AND br.user_id IN " +
            "<foreach collection='userIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "<if test='type != null'> AND br.type = #{type}</if> ORDER BY br.id DESC</script>")
    List<BuyerReviewItemVO> listItemsByUsers(@Param("merchantId") Long merchantId,
                                             @Param("userIds") List<Long> userIds,
                                             @Param("type") Integer type);

    /** 用户端：商家对我的评价，分页倒序 */
    @Select("SELECT br.id, br.merchant_id AS merchantId, m.shop_name AS shopName, m.name AS merchantName, " +
            "br.order_id AS orderId, o.order_no AS orderNo, oi.product_id AS productId, p.name AS productName, " +
            "br.type, br.rating, br.content, br.create_time AS createTime, br.update_time AS updateTime " +
            "FROM buyer_review br " +
            "LEFT JOIN merchant m ON m.id = br.merchant_id " +
            "LEFT JOIN orders o ON o.id = br.order_id " +
            "LEFT JOIN order_item oi ON oi.id = br.order_item_id " +
            "LEFT JOIN product p ON p.id = oi.product_id " +
            "WHERE br.user_id = #{userId} ORDER BY br.id DESC")
    IPage<MyReceivedBuyerReviewVO> pageMyReceived(IPage<MyReceivedBuyerReviewVO> page,
                                                  @Param("userId") Long userId);

    /** 评价明细公共查询片段 */
    String ITEM_SELECT = "SELECT br.id, br.order_item_id AS orderItemId, br.order_id AS orderId, " +
            "o.order_no AS orderNo, o.create_time AS orderTime, br.user_id AS userId, " +
            "COALESCE(u.name, '已注销用户') AS userNickname, u.avatar AS userAvatar, u.buyer_good_rate AS buyerGoodRate, " +
            "oi.product_id AS productId, p.name AS productName, " +
            "(SELECT pi.image_url FROM product_image pi WHERE pi.product_id = oi.product_id ORDER BY pi.sort_order, pi.id LIMIT 1) AS productImage, " +
            "oi.quantity AS quantity, oi.status AS itemStatus, br.type AS type, br.rating AS rating, " +
            "br.content AS content, br.create_time AS createTime, br.update_time AS updateTime " +
            "FROM buyer_review br " +
            "JOIN orders o ON o.id = br.order_id " +
            "LEFT JOIN user u ON u.id = br.user_id AND u.deleted = 0 " +
            "LEFT JOIN order_item oi ON oi.id = br.order_item_id " +
            "LEFT JOIN product p ON p.id = oi.product_id ";
}
