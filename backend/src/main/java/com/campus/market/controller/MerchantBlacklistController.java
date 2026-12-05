package com.campus.market.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.campus.market.common.BusinessException;
import com.campus.market.common.Result;
import com.campus.market.common.ResultCode;
import com.campus.market.dto.BlacklistDTO;
import com.campus.market.dto.BuyerBlacklistVO;
import com.campus.market.service.BuyerBlacklistService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

/**
 * 商家端买家黑名单
 */
@RestController
@RequestMapping("/api/merchant/blacklist")
public class MerchantBlacklistController {

    @Resource
    private BuyerBlacklistService blacklistService;

    /** 黑名单分页 */
    @GetMapping
    public Result<IPage<BuyerBlacklistVO>> list(@RequestAttribute("userId") Long merchantId,
                                                @RequestAttribute("role") String role,
                                                @RequestParam(required = false) String keyword,
                                                @RequestParam(defaultValue = "1") Integer page,
                                                @RequestParam(defaultValue = "10") Integer size) {
        checkRole(role);
        return Result.success(blacklistService.listMerchant(merchantId, keyword, page, size));
    }

    /** 本店生效中的被拉黑买家ID（评价页标记用） */
    @GetMapping("/ids")
    public Result<List<Long>> ids(@RequestAttribute("userId") Long merchantId,
                                  @RequestAttribute("role") String role) {
        checkRole(role);
        return Result.success(blacklistService.activeUserIdsByMerchant(merchantId));
    }

    /** 拉黑买家 */
    @PostMapping
    public Result<Long> blacklist(@RequestAttribute("userId") Long merchantId,
                                  @RequestAttribute("role") String role,
                                  @Valid @RequestBody BlacklistDTO dto) {
        checkRole(role);
        Long id = blacklistService.blacklistByMerchant(merchantId, dto, merchantId);
        return Result.success("已拉黑该买家", id);
    }

    /** 解除拉黑 */
    @PostMapping("/{id}/revoke")
    public Result<Void> revoke(@RequestAttribute("userId") Long merchantId,
                               @RequestAttribute("role") String role,
                               @PathVariable("id") Long id) {
        checkRole(role);
        blacklistService.revokeByMerchant(id, merchantId, merchantId);
        return Result.success("已解除拉黑", null);
    }

    private void checkRole(String role) {
        if (!"merchant".equals(role)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
