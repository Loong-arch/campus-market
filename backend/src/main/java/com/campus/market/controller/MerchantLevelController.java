package com.campus.market.controller;

import com.campus.market.common.BusinessException;
import com.campus.market.common.Result;
import com.campus.market.common.ResultCode;
import com.campus.market.entity.CommissionConfig;
import com.campus.market.entity.MerchantLevel;
import com.campus.market.entity.MerchantLevelEval;
import com.campus.market.service.MerchantLevelService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;
import java.util.Map;

/**
 * 管理员：商家等级费率/门槛配置、动态评估与建议确认
 */
@RestController
@RequestMapping("/api/admin")
public class MerchantLevelController {

    @Resource
    private MerchantLevelService merchantLevelService;

    /** 五档费率与门槛 */
    @GetMapping("/merchant-levels")
    public Result<List<MerchantLevel>> listLevels(@RequestAttribute("role") String role) {
        checkAdmin(role);
        return Result.success(merchantLevelService.listLevels());
    }

    /** 修改费率与门槛（只影响之后结算） */
    @PutMapping("/merchant-levels")
    public Result<Void> updateLevels(@RequestAttribute("role") String role,
                                     @RequestBody List<MerchantLevel> levels) {
        checkAdmin(role);
        merchantLevelService.updateLevels(levels);
        return Result.success("费率与门槛已更新，仅影响之后的结算", null);
    }

    /** 商家列表 + 近窗口指标 + 待确认建议 */
    @GetMapping("/merchant-level/overview")
    public Result<List<Map<String, Object>>> overview(@RequestAttribute("role") String role) {
        checkAdmin(role);
        return Result.success(merchantLevelService.adminOverview());
    }

    /** 立即执行一次评估（平时由每月1日定时任务执行） */
    @PostMapping("/merchant-level/evaluate")
    public Result<Integer> evaluate(@RequestAttribute("role") String role) {
        checkAdmin(role);
        return Result.success(merchantLevelService.evaluateAll("system"));
    }

    /** 评估记录，status=0 只看待确认 */
    @GetMapping("/merchant-level/evals")
    public Result<List<MerchantLevelEval>> evals(@RequestAttribute("role") String role,
                                                 @RequestParam(required = false) Integer status) {
        checkAdmin(role);
        return Result.success(merchantLevelService.listEvals(status));
    }

    /** 确认/忽略等级建议 */
    @PostMapping("/merchant-level/evals/{id}/confirm")
    public Result<Void> confirmEval(@RequestAttribute("role") String role,
                                    @RequestAttribute("userId") Long adminId,
                                    @PathVariable("id") Long evalId,
                                    @RequestBody(required = false) Map<String, Object> body) {
        checkAdmin(role);
        boolean approve = body == null || body.get("approve") == null
                || Boolean.parseBoolean(String.valueOf(body.get("approve")));
        merchantLevelService.confirmEval(evalId, approve, adminId);
        return Result.success(approve ? "建议已生效" : "建议已忽略", null);
    }

    /** 评估全局配置 */
    @GetMapping("/commission/config")
    public Result<CommissionConfig> getConfig(@RequestAttribute("role") String role) {
        checkAdmin(role);
        return Result.success(merchantLevelService.getConfig());
    }

    /** 修改评估全局配置 */
    @PutMapping("/commission/config")
    public Result<Void> updateConfig(@RequestAttribute("role") String role,
                                     @RequestBody CommissionConfig config) {
        checkAdmin(role);
        merchantLevelService.updateConfig(config);
        return Result.success("配置已保存", null);
    }

    private void checkAdmin(String role) {
        if (!"admin".equals(role)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
