package com.campus.market.controller;

import com.campus.market.common.BusinessException;
import com.campus.market.common.Result;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.PunishDTO;
import com.campus.market.dto.RevokeDTO;
import com.campus.market.entity.MerchantPunishment;
import com.campus.market.service.MerchantPunishmentService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

/**
 * 管理员商家处罚接口
 * 限时封禁 / 关店下架 / 提前解除 / 处罚历史
 */
@RestController
@RequestMapping("/api/admin")
public class AdminMerchantPunishmentController {

    @Resource
    private MerchantPunishmentService punishmentService;

    /**
     * 处罚商家
     * body: { "type": 1|2, "days": 7, "reason": "..." }
     */
    @PostMapping("/merchants/{id}/punish")
    public Result<Long> punish(@RequestAttribute("role") String role,
                               @RequestAttribute("userId") Long adminId,
                               @PathVariable("id") Long merchantId,
                               @Valid @RequestBody PunishDTO dto) {
        checkAdmin(role);
        Long id = punishmentService.punish(merchantId, dto, adminId);
        return Result.success(dto.getType() == 1 ? "已执行限时封禁" : "已执行关店下架", id);
    }

    /**
     * 提前解除处罚
     * body: { "type": 1|2 }
     */
    @PostMapping("/merchants/{id}/revoke")
    public Result<Void> revoke(@RequestAttribute("role") String role,
                               @RequestAttribute("userId") Long adminId,
                               @PathVariable("id") Long merchantId,
                               @Valid @RequestBody RevokeDTO dto) {
        checkAdmin(role);
        punishmentService.revoke(merchantId, dto.getType(), adminId);
        return Result.success(dto.getType() == 1 ? "已解除封禁" : "已恢复营业", null);
    }

    /**
     * 商家处罚历史（含生效中/已解除/已到期）
     */
    @GetMapping("/merchants/{id}/punishments")
    public Result<List<MerchantPunishment>> punishments(@RequestAttribute("role") String role,
                                                        @PathVariable("id") Long merchantId) {
        checkAdmin(role);
        return Result.success(punishmentService.list(merchantId));
    }

    private void checkAdmin(String role) {
        if (!"admin".equals(role)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
