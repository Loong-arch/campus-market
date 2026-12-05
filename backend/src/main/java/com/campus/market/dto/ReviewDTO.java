package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/**
 * 评价表单
 * 三类评价共用：买家评商品、买家评商家、商家评买家，按接口使用对应字段
 */
@Data
public class ReviewDTO {

    /** 商品ID（买家评商品） */
    private Long productId;

    /** 订单明细ID（买家评商品，确保购买后可评） */
    private Long orderItemId;

    /** 商家ID（买家评商家服务） */
    private Long merchantId;

    /** 买家用户ID（商家评买家） */
    private Long userId;

    /** 订单ID（商家相关评价） */
    private Long orderId;

    /** 评价类型（商家评买家）：1购买评价 2退货评价，缺省按购买评价处理 */
    private Integer type;

    /** 文字评价 */
    @NotBlank(message = "评价内容不能为空")
    @Size(max = 500, message = "评价内容不能超过500字")
    private String content;

    /** 星级 1-5 */
    @NotNull(message = "星级不能为空")
    @Min(value = 1, message = "星级最低1星")
    @Max(value = 5, message = "星级最高5星")
    private Integer rating;
}
