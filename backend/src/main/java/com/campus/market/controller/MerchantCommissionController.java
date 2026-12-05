package com.campus.market.controller;

import com.campus.market.common.BusinessException;
import com.campus.market.common.Result;
import com.campus.market.common.ResultCode;
import com.campus.market.service.MerchantLevelService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;
import java.util.Map;

/**
 * 商家端：等级费率、近90天经营指标、手续费明细
 */
@RestController
@RequestMapping("/api/merchant")
public class MerchantCommissionController {

    @Resource
    private MerchantLevelService merchantLevelService;

    /** 当前等级/费率、窗口指标、升级差距、待确认建议 */
    @GetMapping("/commission/overview")
    public Result<Map<String, Object>> overview(@RequestAttribute("role") String role,
                                                 @RequestAttribute("userId") Long merchantId) {
        checkMerchant(role);
        return Result.success(merchantLevelService.merchantDetail(merchantId));
    }

    /** 手续费明细（已结算/已退款，含冲正说明） */
    @GetMapping("/commission/records")
    public Result<List<Map<String, Object>>> records(@RequestAttribute("role") String role,
                                                     @RequestAttribute("userId") Long merchantId) {
        checkMerchant(role);
        return Result.success(merchantLevelService.merchantFeeRecords(merchantId));
    }

    private void checkMerchant(String role) {
        if (!"merchant".equals(role)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
    }
}
