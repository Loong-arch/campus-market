package com.campus.market.dto;

import lombok.Data;

/**
 * 首页轮播图返回对象（公开接口只暴露展示所需字段）
 */
@Data
public class BannerVO {

    /** 主键ID */
    private Long id;

    /** 标题 */
    private String title;

    /** 轮播图片URL */
    private String imageUrl;

    /** 跳转类型:1商品详情,2店铺页 */
    private Integer linkType;

    /** 跳转目标ID（商品ID或商家ID） */
    private String linkValue;

    /** 排序，越小越靠前 */
    private Integer sortOrder;
}
