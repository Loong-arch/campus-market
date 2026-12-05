package com.campus.market.controller;

import com.campus.market.common.BusinessException;
import com.campus.market.common.Result;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.ReturnApplyDTO;
import com.campus.market.dto.ReturnAuditDTO;
import com.campus.market.entity.ReturnRequest;
import com.campus.market.service.OrderService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

/**
 * 退货接口
 * 买家发起退货申请；商家审核退货
 */
@RestController
@RequestMapping("/api/returns")
public class ReturnController {

    @Resource
    private OrderService orderService;

    /**
     * 买家发起退货申请（仅确认收货后24小时内允许）
     * body: { "orderItemId": 1, "reason": "质量问题" }
     */
    @PostMapping
    public Result<Void> apply(@RequestAttribute("userId") Long userId,
                              @RequestAttribute("role") String role,
                              @Valid @RequestBody ReturnApplyDTO dto) {
        checkRole(role, "user");
        orderService.applyReturn(userId, dto.getOrderItemId(), dto.getReason());
        return Result.success("退货申请已提交，等待商家审核", null);
    }

    /**
     * 商家审核退货申请（通过则退款给买家钱包）
     * body: { "approve": true, "remark": "同意退货" }
     */
    @PostMapping("/{id}/audit")
    public Result<Void> audit(@RequestAttribute("userId") Long merchantId,
                              @RequestAttribute("role") String role,
                              @PathVariable("id") Long returnId,
                              @Valid @RequestBody ReturnAuditDTO dto) {
        checkRole(role, "merchant");
        orderService.auditReturn(merchantId, returnId, dto.getApprove(), dto.getRemark());
        return Result.success(dto.getApprove() ? "退货审核通过，已退款" : "退货申请已拒绝", null);
    }

    /**
     * 我的退货申请列表
     */
    @GetMapping
    public Result<List<ReturnRequest>> myReturns(@RequestAttribute("userId") Long userId,
                                                 @RequestAttribute("role") String role) {
        checkRole(role, "user");
        return Result.success(orderService.listMyReturns(userId));
    }

    /** 角色校验：仅允许指定角色访问 */
    private void checkRole(String role, String expected) {
        if (!expected.equals(role)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
