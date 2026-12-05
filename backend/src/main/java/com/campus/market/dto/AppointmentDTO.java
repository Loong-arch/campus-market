package com.campus.market.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.time.LocalDateTime;

/**
 * 交易约定发起/改约表单
 * 联系人、电话由后端取自买家资料快照，不由前端提交
 */
@Data
public class AppointmentDTO {

    /** 商家ID（买家发起时必填；商家发起时忽略） */
    private Long merchantId;

    /** 约定交易时间 */
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime meetTime;

    /** 约定交易地点 */
    @NotBlank(message = "请填写约定交易地点")
    @Size(max = 200, message = "交易地点不能超过200个字符")
    private String meetPlace;

    /** 留言 */
    @Size(max = 255, message = "留言不能超过255个字符")
    private String remark;
}
