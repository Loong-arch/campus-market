package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 轮播图新增/编辑表单
 * 时间字段用字符串接收（前端日期选择器输出 yyyy-MM-dd HH:mm:ss），由服务端解析
 */
@Data
public class BannerDTO {

    /** 标题（可空） */
    private String title;

    /** 轮播图片URL */
    @NotBlank(message = "请上传轮播图片")
    private String imageUrl;

    /** 跳转类型:1商品详情,2店铺页 */
    @NotNull(message = "请选择跳转类型")
    private Integer linkType;

    /** 跳转目标ID（商品ID或商家ID） */
    @NotBlank(message = "请填写跳转目标ID")
    private String linkValue;

    /** 排序，越小越靠前 */
    private Integer sortOrder;

    /** 状态:1启用,0停用 */
    private Integer status;

    /** 生效开始时间，空表示立即生效 */
    private String startTime;

    /** 生效结束时间，空表示长期有效 */
    private String endTime;
}
