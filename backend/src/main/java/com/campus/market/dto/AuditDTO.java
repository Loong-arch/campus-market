package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 审核请求（管理员审核用户/商家）
 */
@Data
public class AuditDTO {

    /** 是否通过：true 通过，false 驳回 */
    @NotNull(message = "请指定审核结果")
    private Boolean pass;

    /** 审核备注（驳回时可填写原因） */
    private String remark;
}
