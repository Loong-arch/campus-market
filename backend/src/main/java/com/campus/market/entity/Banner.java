package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 首页轮播图实体，对应 banner 表
 * 仅支持跳转商品详情与店铺页，不支持外链
 */
@Data
@TableName("banner")
public class Banner {

    /** 主键ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 标题（后台识别与无障碍文案，可空） */
    private String title;

    /** 轮播图片URL（/upload/banner/xxx） */
    private String imageUrl;

    /** 跳转类型:1商品详情,2店铺页 */
    private Integer linkType;

    /** 跳转目标ID（商品ID或商家ID） */
    private String linkValue;

    /** 排序，越小越靠前 */
    private Integer sortOrder;

    /** 生效开始时间，空表示立即生效 */
    private LocalDateTime startTime;

    /** 生效结束时间，空表示长期有效 */
    private LocalDateTime endTime;

    /** 状态:1启用,0停用 */
    private Integer status;

    /** 逻辑删除:0否,1是 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
