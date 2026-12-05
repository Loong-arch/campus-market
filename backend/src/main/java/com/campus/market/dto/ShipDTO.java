package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.Size;

/**
 * 商家发货表单
 */
@Data
public class ShipDTO {

    /** 发货备注（可选） */
    @Size(max = 255, message = "发货备注不能超过255个字符")
    private String remark;
}
