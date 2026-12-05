package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 退货审核表单（商家操作）
 */
@Data
public class ReturnAuditDTO {

    /** 是否同意退货 */
    @NotNull(message = "审核结果不能为空")
    private Boolean approve;

    /** 审核备注 */
    private String remark;
}
