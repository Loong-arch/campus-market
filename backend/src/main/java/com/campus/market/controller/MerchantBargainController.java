package com.campus.market.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.common.BusinessException;
import com.campus.market.common.Result;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.BargainReplyDTO;
import com.campus.market.dto.BargainVO;
import com.campus.market.service.BargainService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;

/**
 * 议价接口（商家）
 * 查看本店收到的报价、接受或拒绝报价
 */
@RestController
@RequestMapping("/api/merchant/bargains")
public class MerchantBargainController {

    @Resource
    private BargainService bargainService;

    /**
     * 本店收到的议价列表（分页，可按状态筛选）
     * GET /api/merchant/bargains?status=0&page=1&size=10
     */
    @GetMapping
    public Result<IPage<BargainVO>> list(@RequestAttribute("userId") Long merchantId,
                                         @RequestAttribute("role") String role,
                                         @RequestParam(value = "status", required = false) Integer status,
                                         @RequestParam(value = "page", defaultValue = "1") Integer page,
                                         @RequestParam(value = "size", defaultValue = "10") Integer size) {
        checkRole(role, "merchant");
        return Result.success(bargainService.listMerchant(merchantId, status, page, size));
    }

    /**
     * 接受报价：成交价=买家出价，给出24小时下单有效期
     * body: { "replyMessage": "可以，按此价成交" }
     */
    @PutMapping("/{id}/accept")
    public Result<Void> accept(@RequestAttribute("userId") Long merchantId,
                               @RequestAttribute("role") String role,
                               @PathVariable("id") Long id,
                               @Valid @RequestBody(required = false) BargainReplyDTO dto) {
        checkRole(role, "merchant");
        bargainService.accept(merchantId, id, dto == null ? null : dto.getReplyMessage());
        return Result.success("已接受该报价", null);
    }

    /**
     * 拒绝报价
     * body: { "replyMessage": "价格太低" }
     */
    @PutMapping("/{id}/reject")
    public Result<Void> reject(@RequestAttribute("userId") Long merchantId,
                               @RequestAttribute("role") String role,
                               @PathVariable("id") Long id,
                               @Valid @RequestBody(required = false) BargainReplyDTO dto) {
        checkRole(role, "merchant");
        bargainService.reject(merchantId, id, dto == null ? null : dto.getReplyMessage());
        return Result.success("已拒绝该报价", null);
    }

    /** 角色校验：仅允许指定角色访问 */
    private void checkRole(String role, String expected) {
        if (!expected.equals(role)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
