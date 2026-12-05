package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * 商品发布表单（图片通过 MultipartFile 单独上传）
 */
@Data
public class ProductPublishDTO {

    /** 商品名称 */
    @NotBlank(message = "商品名称不能为空")
    private String name;

    /** 商品类别 */
    @NotBlank(message = "商品类别不能为空")
    private String category;

    /** 原价 */
    @NotNull(message = "原价不能为空")
    private BigDecimal originalPrice;

    /** 折扣价（成交价） */
    @NotNull(message = "折扣价不能为空")
    private BigDecimal discountPrice;

    /** 尺寸 */
    private String size;

    /** 使用说明 */
    private String description;

    /** 是否允许议价:0否,1是 */
    private Integer allowBargain;

    /** 商品数量/库存 */
    @NotNull(message = "库存不能为空")
    private Integer stock;

    /** 新旧程度:1全新,2九成新,3八成新,4七成新,5六成新及以下 */
    private Integer conditionLevel;
}
