package com.campus.market.common;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 统一状态码枚举
 * code 遵循 HTTP 语义 + 业务细分
 */
@Getter
@AllArgsConstructor
public enum ResultCode {

    /** 成功 */
    SUCCESS(200, "操作成功"),

    /** 参数错误 */
    BAD_REQUEST(400, "请求参数错误"),

    /** 未登录或登录过期 */
    UNAUTHORIZED(401, "未登录或登录已过期"),

    /** 无权限 */
    FORBIDDEN(403, "没有操作权限"),

    /** 资源不存在 */
    NOT_FOUND(404, "资源不存在"),

    /** 业务错误（默认） */
    ERROR(500, "系统繁忙，请稍后重试"),

    /** 具体业务错误码示例 */
    USER_NOT_FOUND(1001, "用户不存在"),
    PASSWORD_ERROR(1002, "账号或密码错误"),
    USER_NOT_AUDITED(1003, "账号尚未审核通过"),
    USER_BANNED(1004, "账号已被封禁"),
    CAPTCHA_ERROR(1005, "验证码错误"),
    STOCK_NOT_ENOUGH(2001, "商品库存不足"),
    BALANCE_NOT_ENOUGH(2002, "钱包余额不足"),
    RETURN_TIME_EXPIRED(3001, "已超过24小时退货时限"),
    ORDER_NOT_CONFIRMED(3002, "订单尚未确认收货");

    private final Integer code;
    private final String message;
}
