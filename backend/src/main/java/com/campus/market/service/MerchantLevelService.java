package com.campus.market.service;

import com.campus.market.entity.CommissionConfig;
import com.campus.market.entity.MerchantLevel;
import com.campus.market.entity.MerchantLevelEval;

import java.util.List;
import java.util.Map;

/**
 * 商家等级与费率配置、动态评估服务
 */
public interface MerchantLevelService {

    /** 五档费率与门槛 */
    List<MerchantLevel> listLevels();

    /** 管理员修改费率与门槛（只影响之后结算，历史订单不重算） */
    void updateLevels(List<MerchantLevel> levels);

    /** 全局评估配置 */
    CommissionConfig getConfig();

    /** 管理员修改全局配置 */
    void updateConfig(CommissionConfig config);

    /** 管理端：商家列表 + 近90天指标 + 待确认建议 */
    List<Map<String, Object>> adminOverview();

    /** 执行一次全量评估，返回评估商家数 */
    int evaluateAll(String handler);

    /** 评估记录（status 为空查全部，0 只查待确认） */
    List<MerchantLevelEval> listEvals(Integer status);

    /** 管理员确认/忽略等级建议 */
    void confirmEval(Long evalId, boolean approve, Long adminId);

    /** 商家端：当前等级/费率、窗口指标、升级差距、待确认建议 */
    Map<String, Object> merchantDetail(Long merchantId);

    /** 商家端：手续费明细（已结算/已退款，含冲正说明） */
    List<Map<String, Object>> merchantFeeRecords(Long merchantId);
}
