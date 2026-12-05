package com.campus.market.dto;

import lombok.Data;

import javax.validation.constraints.Size;

/**
 * 商家处理议价时的回应备注
 */
@Data
public class BargainReplyDTO {

    /** 回应备注（拒绝原因等，选填） */
    @Size(max = 200, message = "回应备注不能超过200字")
    private String replyMessage;
}
