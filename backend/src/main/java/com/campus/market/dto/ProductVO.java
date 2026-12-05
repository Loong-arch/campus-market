package com.campus.market.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 商品详情返回对象（含商品基本信息 + 图片列表）
 */
@Data
public class ProductVO {

    /** 主键ID */
    private Long id;

    /** 商家ID */
    private Long merchantId;

    /** 商家店铺名称 */
    private String shopName;

    /** 商家名称（店铺名为空时用于拼“XXX店”兜底） */
    private String merchantName;

    /** 商品名称 */
    private String name;

    /** 商品类别 */
    private String category;

    /** 原价 */
    private BigDecimal originalPrice;

    /** 折扣价（成交价） */
    private BigDecimal discountPrice;

    /** 尺寸 */
    private String size;

    /** 使用说明 */
    private String description;

    /** 是否允许议价:0否,1是 */
    private Integer allowBargain;

    /** 库存 */
    private Integer stock;

    /** 新旧程度 */
    private Integer conditionLevel;

    /** 状态:0创建,1待审核,2已发布,3锁定,4已售出,5已下架 */
    private Integer status;

    /** 历史销量 */
    private Integer salesCount;

    /** 好评率(%) */
    private BigDecimal goodRate;

    /** 列表封面图：取 product_image 中 sort_order 最小的一张，无图时为 null */
    private String coverImage;

    /** 图片URL列表 */
    private List<String> images;

    /** 创建时间 */
    private LocalDateTime createTime;
}
