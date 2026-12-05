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
 * 管理员平台级买家黑名单
 */
@RestController
@RequestMapping("/api/admin")
public class AdminBuyerBlacklistController {

    @Resource
    private BuyerBlacklistService blacklistService;

    /** 平台黑名单分页 */
    @GetMapping("/blacklist/platform")
    public Result<IPage<BuyerBlacklistVO>> list(@RequestAttribute("role") String role,
                                                @RequestParam(required = false) String keyword,
                                                @RequestParam(defaultValue = "1") Integer page,
                                                @RequestParam(defaultValue = "10") Integer size) {
        checkAdmin(role);
        return Result.success(blacklistService.listPlatform(keyword, page, size));
    }

    /** 平台级生效中的被拉黑买家ID（用户管理页标记用） */
    @GetMapping("/blacklist/platform/ids")
    public Result<List<Long>> ids(@RequestAttribute("role") String role) {
        checkAdmin(role);
        return Result.success(blacklistService.activePlatformUserIds());
    }

    /** 平台拉黑买家 */
    @PostMapping("/users/{id}/blacklist")
    public Result<Long> blacklist(@RequestAttribute("role") String role,
                                  @RequestAttribute("userId") Long adminId,
                                  @PathVariable("id") Long userId,
                                  @Valid @RequestBody BlacklistDTO dto) {
        checkAdmin(role);
        Long id = blacklistService.blacklistByAdmin(userId, dto, adminId);
        return Result.success("已限制该买家平台购买", id);
    }

    /** 解除平台拉黑 */
    @PostMapping("/users/{id}/blacklist/revoke")
    public Result<Void> revoke(@RequestAttribute("role") String role,
                               @RequestAttribute("userId") Long adminId,
                               @PathVariable("id") Long userId) {
        checkAdmin(role);
        blacklistService.revokePlatform(userId, adminId);
        return Result.success("已解除平台购买限制", null);
    }

    private void checkAdmin(String role) {
        if (!"admin".equals(role)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
